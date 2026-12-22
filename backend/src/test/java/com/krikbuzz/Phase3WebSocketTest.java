package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.websocket.WsSessionRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class Phase3WebSocketTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private WsSessionRegistry wsSessionRegistry;

    private HttpClient httpClient;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        httpClient = HttpClient.newHttpClient();
        HttpRequest loginReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                        "email", "admin@krikbuzz.live",
                        "password", "Admin@12345"
                ))))
                .build();
        HttpResponse<String> resp = httpClient.send(loginReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        adminToken = objectMapper.readTree(resp.body()).get("token").asText();
    }

    @Test
    void fansOutEveryBallTo50ClientsWithinOneSecond() throws Exception {
        String matchId = "ws-load-50";
        ensureMatch(matchId);

        int clientCount = 50;
        List<WebSocket> sockets = new ArrayList<>(clientCount);
        CountDownLatch receivedLatch = new CountDownLatch(clientCount);
        AtomicLong maxLatencyMs = new AtomicLong(0);
        AtomicInteger expectedSeq = new AtomicInteger(-1);
        AtomicLong startNanos = new AtomicLong(0);
        List<Integer> receivedSeqs = java.util.Collections.synchronizedList(new ArrayList<>(clientCount));

        for (int i = 0; i < clientCount; i++) {
            WebSocket ws = httpClient.newWebSocketBuilder()
                    .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=" + matchId + "&since=0"),
                            new BufferingListener(msg -> {
                                try {
                                    JsonNode node = objectMapper.readTree(msg);
                                    if ("ball".equals(node.path("type").asText())) {
                                        int seq = node.path("seq").asInt();
                                        receivedSeqs.add(seq);
                                        long start = startNanos.get();
                                        if (start > 0) {
                                            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                                            maxLatencyMs.accumulateAndGet(elapsedMs, Math::max);
                                        }
                                        receivedLatch.countDown();
                                    }
                                } catch (Exception ignored) {
                                }
                            }))
                    .get(5, TimeUnit.SECONDS);
            sockets.add(ws);
        }

        // Wait until all 50 sessions are registered on the server
        waitUntil(() -> wsSessionRegistry.activeConnectionCount(matchId) == clientCount, 5000);

        startNanos.set(System.nanoTime());
        JsonNode simResponse = simulateBall(matchId, Map.of("outcome", "6"));
        int actualSeq = simResponse.get("balls").get(0).get("seq").asInt();
        expectedSeq.set(actualSeq);

        assertTrue(receivedLatch.await(1000, TimeUnit.MILLISECONDS),
                "All 50 WebSocket clients must receive the ball within 1000ms (got "
                        + (clientCount - receivedLatch.getCount()) + "/50)");
        assertTrue(maxLatencyMs.get() < 1000,
                "Max delivery latency must be < 1000ms, was " + maxLatencyMs.get() + "ms");
        assertEquals(clientCount, receivedSeqs.size());
        assertTrue(receivedSeqs.stream().allMatch(s -> s == expectedSeq.get()),
                "Every client must receive matching seq " + expectedSeq.get());

        System.out.println("Phase3 50-client WS fan-out passed! maxLatencyMs=" + maxLatencyMs.get() + "ms");

        for (WebSocket ws : sockets) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
        }
    }

    @Test
    void reconnectingClientGetsMissedBallsInOrderBeforeLiveOnes() throws Exception {
        String matchId = "ws-replay-match";
        ensureMatch(matchId);

        // Simulate balls 1, 2, 3
        simulateBall(matchId, Map.of("count", 3, "outcome", "1"));

        BlockingQueue<Integer> firstConnSeqs = new LinkedBlockingQueue<>();
        WebSocket firstWs = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=" + matchId + "&since=0"),
                        new BufferingListener(msg -> extractSeq(msg, firstConnSeqs)))
                .get(5, TimeUnit.SECONDS);

        assertEquals(1, firstConnSeqs.poll(2, TimeUnit.SECONDS));
        assertEquals(2, firstConnSeqs.poll(2, TimeUnit.SECONDS));
        assertEquals(3, firstConnSeqs.poll(2, TimeUnit.SECONDS));
        firstWs.sendClose(WebSocket.NORMAL_CLOSURE, "disconnect").get(2, TimeUnit.SECONDS);

        // While disconnected, simulate balls 4, 5, 6, 7
        simulateBall(matchId, Map.of("count", 4, "outcome", "2"));

        // Reconnect with since=3 -> must receive 4, 5, 6, 7 in strict order BEFORE live ball 8
        BlockingQueue<Integer> reconnectSeqs = new LinkedBlockingQueue<>();
        WebSocket secondWs = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=" + matchId + "&since=3"),
                        new BufferingListener(msg -> extractSeq(msg, reconnectSeqs)))
                .get(5, TimeUnit.SECONDS);

        assertEquals(4, reconnectSeqs.poll(2, TimeUnit.SECONDS));
        assertEquals(5, reconnectSeqs.poll(2, TimeUnit.SECONDS));
        assertEquals(6, reconnectSeqs.poll(2, TimeUnit.SECONDS));
        assertEquals(7, reconnectSeqs.poll(2, TimeUnit.SECONDS));

        // Now trigger live ball 8
        simulateBall(matchId, Map.of("outcome", "4"));
        assertEquals(8, reconnectSeqs.poll(2, TimeUnit.SECONDS));

        // No duplicate balls queued
        assertEquals(null, reconnectSeqs.poll(250, TimeUnit.MILLISECONDS));

        secondWs.sendClose(WebSocket.NORMAL_CLOSURE, "done");
    }

    @Test
    void invalidWebSocketQueryClosesWithBadData() throws Exception {
        CompletableFuture<Integer> closeCode = new CompletableFuture<>();
        httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        closeCode.complete(statusCode);
                        return CompletableFuture.completedFuture(null);
                    }
                })
                .get(5, TimeUnit.SECONDS);

        Integer code = closeCode.get(3, TimeUnit.SECONDS);
        assertNotNull(code);
        assertEquals(1007, code);
    }

    private void extractSeq(String msg, BlockingQueue<Integer> queue) {
        try {
            JsonNode node = objectMapper.readTree(msg);
            if ("ball".equals(node.path("type").asText())) {
                queue.add(node.path("seq").asInt());
            }
        } catch (Exception ignored) {
        }
    }

    private JsonNode simulateBall(String matchId, Map<String, Object> body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/matches/" + matchId + "/simulate"))
                .header("Authorization", "Bearer " + adminToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode(), "simulate failed: " + resp.body());
        return objectMapper.readTree(resp.body());
    }

    private void ensureMatch(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            matchRepository.save(new MatchEntity(
                    matchId, "IND vs AUS - WS Test", "IND", "AUS", "IND",
                    "LIVE", 1, 20, null, 0, 0, 0, 0, Instant.now()
            ));
        }
    }

    private void waitUntil(java.util.function.BooleanSupplier condition, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(20);
        }
        assertTrue(condition.getAsBoolean(), "Condition not met within " + timeoutMs + "ms");
    }

    private static final class BufferingListener implements WebSocket.Listener {
        private final java.util.function.Consumer<String> onMessage;
        private final StringBuilder partial = new StringBuilder();

        private BufferingListener(java.util.function.Consumer<String> onMessage) {
            this.onMessage = onMessage;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                String complete = partial.toString();
                partial.setLength(0);
                onMessage.accept(complete);
            }
            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }
    }
}
