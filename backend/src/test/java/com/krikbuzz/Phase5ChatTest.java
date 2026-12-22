package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class Phase5ChatTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    private HttpClient httpClient;

    @BeforeEach
    void setUp() {
        httpClient = HttpClient.newHttpClient();
    }

    @Test
    void enforcesAuthModerationRateLimitAndBroadcastsRealtimeChat() throws Exception {
        String matchId = "chat-test-match";
        if (!matchRepository.existsById(matchId)) {
            matchRepository.save(new MatchEntity(
                    matchId, "IND vs AUS - Chat Test", "IND", "AUS", "IND",
                    "LIVE", 1, 20, null, 0, 0, 0, 0, Instant.now()
            ));
        }

        String tokenA = signupFan("chat.a@example.com", "Rohan");
        String tokenB = signupFan("chat.b@example.com", "Meera");

        // Unauthenticated -> 401
        assertEquals(401, postChat(matchId, null, "Hello!").statusCode());

        // Blank message -> 400
        assertEquals(400, postChat(matchId, tokenA, "   ").statusCode());

        // Subscribe WS client for chat events
        BlockingQueue<JsonNode> chatEvents = new LinkedBlockingQueue<>();
        WebSocket ws = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://localhost:" + port + "/ws?matchId=" + matchId + "&since=0"),
                        new WebSocket.Listener() {
                            private final StringBuilder partial = new StringBuilder();

                            @Override
                            public void onOpen(WebSocket webSocket) {
                                webSocket.request(1);
                            }

                            @Override
                            public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                                partial.append(data);
                                if (last) {
                                    try {
                                        JsonNode node = objectMapper.readTree(partial.toString());
                                        if ("chat".equals(node.path("type").asText())) {
                                            chatEvents.add(node);
                                        }
                                    } catch (Exception ignored) {
                                    }
                                    partial.setLength(0);
                                }
                                webSocket.request(1);
                                return CompletableFuture.completedFuture(null);
                            }
                        })
                .get(5, TimeUnit.SECONDS);

        // 1) Abusive message -> 422 and MUST NOT broadcast or persist
        HttpResponse<String> blocked = postChat(matchId, tokenA, "You are an idiot, kill yourself");
        assertEquals(422, blocked.statusCode());
        assertNull(chatEvents.poll(200, TimeUnit.MILLISECONDS), "Blocked message must not broadcast");

        // 2) Safe messages 2..5 (note: blocked attempt counted against rate limit since limit runs BEFORE LLM!)
        // Wait: use User B for exact 5-allowed + 6th-429 test so numbers are crystal clear.
        for (int i = 1; i <= 5; i++) {
            HttpResponse<String> ok = postChat(matchId, tokenB, "What a shot #" + i + "!");
            assertEquals(201, ok.statusCode(), "Message " + i + " should be allowed: " + ok.body());
            JsonNode event = chatEvents.poll(2, TimeUnit.SECONDS);
            assertNotNull(event, "Expected WS chat event for message #" + i);
            assertEquals("Meera", event.get("userName").asText());
            assertEquals("What a shot #" + i + "!", event.get("text").asText());
        }

        // 6th message within 10 seconds -> 429 Too Many Requests
        HttpResponse<String> limited = postChat(matchId, tokenB, "Spam message #6");
        assertEquals(429, limited.statusCode());
        assertNull(chatEvents.poll(200, TimeUnit.MILLISECONDS), "Rate-limited message must not broadcast");

        // User A (separate bucket) is still allowed to post friendly banter
        HttpResponse<String> userAOk = postChat(matchId, tokenA, "India playing so well today!");
        assertEquals(201, userAOk.statusCode());
        JsonNode eventA = chatEvents.poll(2, TimeUnit.SECONDS);
        assertNotNull(eventA);
        assertEquals("Rohan", eventA.get("userName").asText());

        // History returns only the 6 approved messages in chronological order
        HttpResponse<String> hist = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:" + port + "/api/matches/" + matchId + "/chat?limit=50"))
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, hist.statusCode());
        JsonNode messages = objectMapper.readTree(hist.body()).get("messages");
        assertEquals(6, messages.size());
        assertEquals("What a shot #1!", messages.get(0).get("text").asText());
        assertEquals("India playing so well today!", messages.get(5).get("text").asText());

        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
    }

    private String signupFan(String email, String name) throws Exception {
        HttpResponse<String> resp = httpClient.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:" + port + "/api/auth/signup"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", "Password123!",
                                "name", name
                        ))))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(201, resp.statusCode(), "signup failed: " + resp.body());
        return objectMapper.readTree(resp.body()).get("token").asText();
    }

    private HttpResponse<String> postChat(String matchId, String token, String text) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/matches/" + matchId + "/chat"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of("text", text))));
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
