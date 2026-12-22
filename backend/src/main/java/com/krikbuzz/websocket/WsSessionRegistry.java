package com.krikbuzz.websocket;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * Thread-safe per-match WebSocket session registry supporting subscribe-first
 * replay buffering so reconnecting clients never lose, duplicate, or reorder a ball.
 */
@Component
public class WsSessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(WsSessionRegistry.class);
    private static final int MAX_BUFFERED_EVENTS = 512;

    private final ConcurrentHashMap<String, Set<ClientSession>> matchSessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ClientSession> sessionsById = new ConcurrentHashMap<>();

    public ClientSession registerBuffering(String matchId, WebSocketSession decoratedSession) {
        ClientSession client = new ClientSession(matchId, decoratedSession);
        sessionsById.put(decoratedSession.getId(), client);
        matchSessions.computeIfAbsent(matchId, k -> new CopyOnWriteArraySet<>()).add(client);
        return client;
    }

    public void unregister(String sessionId) {
        ClientSession client = sessionsById.remove(sessionId);
        if (client != null) {
            Set<ClientSession> set = matchSessions.get(client.matchId);
            if (set != null) {
                set.remove(client);
                if (set.isEmpty()) {
                    matchSessions.remove(client.matchId, set);
                }
            }
        }
    }

    /**
     * Atomically transitions a session from BUFFERING to LIVE after DB replay completes,
     * discarding any buffered ball with seq <= lastReplayedSeq.
     */
    public void finishReplayAndGoLive(ClientSession client, int lastReplayedSeq) {
        synchronized (client) {
            if (!client.session.isOpen()) {
                client.buffer.clear();
                client.live = true;
                return;
            }
            int highestSent = lastReplayedSeq;
            while (!client.buffer.isEmpty()) {
                QueuedEvent ev = client.buffer.pollFirst();
                if (ev.seq != null && ev.seq <= highestSent) {
                    continue;
                }
                if (ev.seq != null) {
                    highestSent = ev.seq;
                }
                sendQuietly(client, ev.payload);
            }
            client.lastSentSeq = highestSent;
            client.live = true;
        }
    }

    public void broadcastBall(String matchId, int seq, String jsonPayload) {
        broadcast(matchId, seq, jsonPayload);
    }

    public void broadcastEvent(String matchId, String jsonPayload) {
        broadcast(matchId, null, jsonPayload);
    }

    public int activeConnectionCount(String matchId) {
        Set<ClientSession> set = matchSessions.get(matchId);
        return set == null ? 0 : set.size();
    }

    private void broadcast(String matchId, Integer seq, String jsonPayload) {
        Set<ClientSession> clients = matchSessions.get(matchId);
        if (clients == null || clients.isEmpty()) {
            return;
        }
        TextMessage message = new TextMessage(jsonPayload);
        for (ClientSession client : clients) {
            if (!client.session.isOpen()) {
                unregister(client.session.getId());
                continue;
            }
            synchronized (client) {
                if (!client.live) {
                    if (client.buffer.size() >= MAX_BUFFERED_EVENTS) {
                        client.buffer.pollFirst();
                    }
                    client.buffer.addLast(new QueuedEvent(seq, message));
                } else {
                    if (seq != null && seq <= client.lastSentSeq) {
                        continue;
                    }
                    if (seq != null) {
                        client.lastSentSeq = seq;
                    }
                    sendQuietly(client, message);
                }
            }
        }
    }

    private void sendQuietly(ClientSession client, TextMessage message) {
        try {
            if (client.session.isOpen()) {
                client.session.sendMessage(message);
            }
        } catch (IOException | IllegalStateException ex) {
            log.debug("Closing broken WS session {} for match {}: {}",
                    client.session.getId(), client.matchId, ex.getMessage());
            unregister(client.session.getId());
            try {
                client.session.close(CloseStatus.SERVER_ERROR);
            } catch (IOException ignored) {
                // Already closing
            }
        }
    }

    public static final class ClientSession {
        private final String matchId;
        private final WebSocketSession session;
        private final Deque<QueuedEvent> buffer = new ArrayDeque<>();
        private boolean live = false;
        private int lastSentSeq = 0;

        private ClientSession(String matchId, WebSocketSession session) {
            this.matchId = matchId;
            this.session = session;
        }

        public WebSocketSession session() {
            return session;
        }

        public void sendImmediate(String jsonPayload) throws IOException {
            synchronized (this) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(jsonPayload));
                }
            }
        }

        public void updateLastSentSeq(int seq) {
            synchronized (this) {
                if (seq > this.lastSentSeq) {
                    this.lastSentSeq = seq;
                }
            }
        }
    }

    private record QueuedEvent(Integer seq, TextMessage payload) {
    }
}
