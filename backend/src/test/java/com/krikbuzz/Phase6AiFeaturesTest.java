package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
class Phase6AiFeaturesTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    private HttpClient httpClient;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        httpClient = HttpClient.newHttpClient();
        HttpResponse<String> login = postJson("/api/auth/login", null, Map.of(
                "email", "admin@krikbuzz.live",
                "password", "Admin@12345"
        ));
        assertEquals(200, login.statusCode());
        adminToken = objectMapper.readTree(login.body()).get("token").asText();
    }

    @Test
    void generatesAsyncCommentaryGroundedAnswersRefusalsAndInningsSummary() throws Exception {
        String matchId = "ai-test-match";
        if (!matchRepository.existsById(matchId)) {
            matchRepository.save(new MatchEntity(
                    matchId, "IND vs AUS - AI Test", "IND", "AUS", "IND",
                    "LIVE", 1, 1, null, 0, 0, 0, 0, Instant.now()
            ));
        }

        BlockingQueue<JsonNode> commentaryEvents = new LinkedBlockingQueue<>();
        BlockingQueue<JsonNode> summaryEvents = new LinkedBlockingQueue<>();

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
                                        String type = node.path("type").asText();
                                        if ("commentary".equals(type)) {
                                            commentaryEvents.add(node);
                                        } else if ("innings_summary".equals(type)) {
                                            summaryEvents.add(node);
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

        // Simulate 1-over innings with known exact stats:
        // WD (1 extra), 6 (R. Sharma), 4 (R. Sharma), W (R. Sharma out), 0, 0, 0, 0 -> total 11/1 in 1.0 overs
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "WD")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "6")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "4")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "W")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("count", 4, "outcome", "0")).statusCode());

        // Async commentary arrives on WebSocket
        JsonNode comm = commentaryEvents.poll(3, TimeUnit.SECONDS);
        assertNotNull(comm, "Expected async commentary WS event");
        assertTrue(comm.get("commentary").asText().length() > 10);

        // G2: Async innings summary arrives on WS with exactly 3 highlights
        JsonNode summaryEvent = summaryEvents.poll(4, TimeUnit.SECONDS);
        assertNotNull(summaryEvent, "Expected async innings_summary WS event");
        assertEquals(1, summaryEvent.get("innings").asInt());
        assertEquals(3, summaryEvent.get("highlights").size());

        // Wait briefly for DB persistence of commentary & summary, then verify REST endpoints
        HttpResponse<String> ballsResp = get("/api/matches/" + matchId + "/balls?since=0");
        assertEquals(200, ballsResp.statusCode());
        JsonNode balls = objectMapper.readTree(ballsResp.body()).get("balls");
        assertEquals(8, balls.size());
        assertTrue(balls.get(0).get("commentary").asText().length() > 5);

        HttpResponse<String> summariesResp = get("/api/matches/" + matchId + "/summaries");
        assertEquals(200, summariesResp.statusCode());
        assertEquals(1, objectMapper.readTree(summariesResp.body()).get("summaries").size());
        assertEquals(3, objectMapper.readTree(summariesResp.body()).get("summaries").get(0).get("highlights").size());

        // Ask the match: grounded answers match exact computed numbers
        JsonNode topScorer = ask(matchId, "Who is the top scorer?");
        assertTrue(topScorer.get("grounded").asBoolean());
        assertTrue(topScorer.get("answer").asText().contains("R. Sharma"));
        assertTrue(topScorer.get("answer").asText().contains("10 runs"));

        JsonNode topBowler = ask(matchId, "Who has taken the most wickets?");
        assertTrue(topBowler.get("grounded").asBoolean());
        assertTrue(topBowler.get("answer").asText().contains("M. Starc"));
        assertTrue(topBowler.get("answer").asText().contains("1 wicket"));

        JsonNode extras = ask(matchId, "How many extras were bowled?");
        assertTrue(extras.get("grounded").asBoolean());
        assertTrue(extras.get("answer").asText().contains("wides: 1"));

        JsonNode boundaries = ask(matchId, "How many sixes and fours?");
        assertTrue(boundaries.get("grounded").asBoolean());
        assertTrue(boundaries.get("answer").asText().contains("1 four"));
        assertTrue(boundaries.get("answer").asText().contains("1 six"));

        // Ask the match: out-of-scope questions MUST be refused cleanly
        JsonNode weather = ask(matchId, "What is the weather forecast at the stadium?");
        assertFalse(weather.get("grounded").asBoolean());
        assertTrue(weather.get("answer").asText().toLowerCase().contains("cannot answer"));

        JsonNode future = ask(matchId, "Who will win this match?");
        assertFalse(future.get("grounded").asBoolean());

        JsonNode bio = ask(matchId, "What is Virat Kohli's birthday?");
        assertFalse(bio.get("grounded").asBoolean());

        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
    }

    private JsonNode ask(String matchId, String question) throws Exception {
        HttpResponse<String> resp = postJson("/api/matches/" + matchId + "/ask", null, Map.of("question", question));
        assertEquals(200, resp.statusCode(), "ask failed: " + resp.body());
        return objectMapper.readTree(resp.body());
    }

    private HttpResponse<String> postJson(String path, String bearerToken, Map<String, Object> body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
        if (bearerToken != null) {
            b.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return httpClient.send(
                HttpRequest.newBuilder().uri(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }
}
