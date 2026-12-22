package com.krikbuzz.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.websocket.WsSessionRegistry.ClientSession;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Raw WebSocket endpoint at /ws?matchId=<id>&since=<seq>.
 * No STOMP framing — emits plain JSON objects directly as required by the contract.
 */
@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);
    private static final int SEND_TIME_LIMIT_MS = 15_000;
    private static final int BUFFER_SIZE_LIMIT_BYTES = 2 * 1024 * 1024;
    private static final String PONG_PAYLOAD = "{\"type\":\"pong\"}";

    private final WsSessionRegistry registry;
    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    public MatchWebSocketHandler(
            WsSessionRegistry registry,
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ObjectMapper objectMapper
    ) {
        this.registry = registry;
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession rawSession) throws Exception {
        Map<String, String> params = parseQueryParams(rawSession.getUri());
        String matchId = params.get("matchId");
        if (matchId == null || matchId.isBlank()) {
            rawSession.close(CloseStatus.BAD_DATA.withReason("Missing required query parameter: matchId"));
            return;
        }

        int since = 0;
        String sinceParam = params.get("since");
        if (sinceParam != null && !sinceParam.isBlank()) {
            try {
                since = Integer.parseInt(sinceParam.trim());
                if (since < 0) {
                    throw new NumberFormatException("negative");
                }
            } catch (NumberFormatException ex) {
                rawSession.close(CloseStatus.BAD_DATA.withReason("Invalid 'since' query parameter: must be integer >= 0"));
                return;
            }
        }

        MatchEntity match = matchRepository.findById(matchId).orElse(null);
        if (match == null) {
            rawSession.close(CloseStatus.BAD_DATA.withReason("Match not found: " + matchId));
            return;
        }

        WebSocketSession safeSession = new ConcurrentWebSocketSessionDecorator(
                rawSession, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT_BYTES
        );

        // Step 1: Subscribe in BUFFERING mode FIRST so no live ball slips between DB query and live mode.
        ClientSession client = registry.registerBuffering(matchId, safeSession);

        try {
            // Step 2: Replay every persisted ball strictly after 'since' in ascending seq order.
            List<BallEntity> missedBalls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since);
            int lastReplayedSeq = since;
            for (BallEntity ball : missedBalls) {
                String battingTeam = ball.getInnings() == 1 ? match.getTeamA() : match.getTeamB();
                Integer target = ball.getInnings() == 2 ? match.getTargetRuns() : null;
                BallDto dto = BallDto.from(ball, battingTeam, target, match.getStatus());
                client.sendImmediate(objectMapper.writeValueAsString(dto));
                lastReplayedSeq = ball.getSeq();
            }
            client.updateLastSentSeq(lastReplayedSeq);

            // Step 3: Atomically drain buffered live balls with seq > lastReplayedSeq and go LIVE.
            registry.finishReplayAndGoLive(client, lastReplayedSeq);
            log.debug("WS connected session={} match={} since={} replayed={}",
                    rawSession.getId(), matchId, since, missedBalls.size());
        } catch (IOException ex) {
            log.debug("WS replay failed for session {}: {}", rawSession.getId(), ex.getMessage());
            registry.unregister(safeSession.getId());
            if (safeSession.isOpen()) {
                safeSession.close(CloseStatus.SERVER_ERROR);
            }
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        if (payload != null && payload.contains("\"ping\"")) {
            session.sendMessage(new TextMessage(PONG_PAYLOAD));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.unregister(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WS transport error session={}: {}", session.getId(), exception.getMessage());
        registry.unregister(session.getId());
    }

    private Map<String, String> parseQueryParams(URI uri) {
        Map<String, String> result = new HashMap<>();
        if (uri == null) {
            return result;
        }
        UriComponentsBuilder.fromUri(uri).build().getQueryParams()
                .forEach((key, values) -> {
                    if (!values.isEmpty()) {
                        result.put(key, values.get(0));
                    }
                });
        return result;
    }
}
