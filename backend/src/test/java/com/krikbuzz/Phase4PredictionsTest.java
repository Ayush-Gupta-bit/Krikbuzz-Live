package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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
class Phase4PredictionsTest {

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
    void enforcesLockingNoDuplicatesAndScoresWithLiveLeaderboardPush() throws Exception {
        String matchId = "pred-match-1";
        if (!matchRepository.existsById(matchId)) {
            matchRepository.save(new MatchEntity(
                    matchId, "IND vs AUS - Prediction Test", "IND", "AUS", "IND",
                    "LIVE", 1, 5, null, 0, 0, 0, 0, Instant.now()
            ));
        }

        String tokenA = signupFan("pred.a@example.com", "Ananya");
        String tokenB = signupFan("pred.b@example.com", "Bikram");
        String tokenC = signupFan("pred.c@example.com", "Charu");

        // Unauthenticated -> 401
        assertEquals(401, postJson("/api/matches/" + matchId + "/predictions", null, Map.of(
                "innings", 1, "over", 1, "bucket", "0-5"
        )).statusCode());

        // Invalid bucket -> 400
        assertEquals(400, postJson("/api/matches/" + matchId + "/predictions", tokenA, Map.of(
                "innings", 1, "over", 1, "bucket", "5-9"
        )).statusCode());

        // Valid predictions before over 1 starts
        assertEquals(201, postJson("/api/matches/" + matchId + "/predictions", tokenA, Map.of(
                "innings", 1, "over", 1, "bucket", "0-5"
        )).statusCode());
        assertEquals(201, postJson("/api/matches/" + matchId + "/predictions", tokenB, Map.of(
                "innings", 1, "over", 1, "bucket", "6-10"
        )).statusCode());
        assertEquals(201, postJson("/api/matches/" + matchId + "/predictions", tokenC, Map.of(
                "innings", 1, "over", 1, "bucket", "11+"
        )).statusCode());

        // Duplicate prediction for same fan & over -> 409
        assertEquals(409, postJson("/api/matches/" + matchId + "/predictions", tokenA, Map.of(
                "innings", 1, "over", 1, "bucket", "6-10"
        )).statusCode());

        // Open WS listener for live leaderboard events
        BlockingQueue<JsonNode> leaderboardEvents = new LinkedBlockingQueue<>();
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
                                        if ("leaderboard".equals(node.path("type").asText())) {
                                            leaderboardEvents.add(node);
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

        // First ball starts over 1 (4 runs)
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "4")).statusCode());

        // Prediction for over 1 is now LOCKED -> 409
        String tokenD = signupFan("pred.d@example.com", "Dev");
        assertEquals(409, postJson("/api/matches/" + matchId + "/predictions", tokenD, Map.of(
                "innings", 1, "over", 1, "bucket", "0-5"
        )).statusCode());

        // Predict over 2 BEFORE over 2 starts (wides & no-balls test)
        assertEquals(201, postJson("/api/matches/" + matchId + "/predictions", tokenA, Map.of(
                "innings", 1, "over", 2, "bucket", "11+"
        )).statusCode());

        // Finish over 1 with 5 dots -> actual runs = 4 (bucket "0-5")
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("count", 5, "outcome", "0")).statusCode());

        JsonNode lb1Event = leaderboardEvents.poll(3, TimeUnit.SECONDS);
        assertNotNull(lb1Event, "Expected WS leaderboard push after over 1 completed");
        JsonNode lb1 = lb1Event.get("leaderboard");
        assertEquals("Ananya", lb1.get(0).get("name").asText());
        assertEquals(10, lb1.get(0).get("points").asInt());
        assertEquals(1, lb1.get(0).get("exactHits").asInt());
        assertEquals("Bikram", lb1.get(1).get("name").asText());
        assertEquals(3, lb1.get(1).get("points").asInt());
        assertEquals(1, lb1.get(1).get("adjacentHits").asInt());
        assertEquals("Charu", lb1.get(2).get("name").asText());
        assertEquals(0, lb1.get(2).get("points").asInt());

        // Over 2 includes extras: WD(1) + NB(1) + 4 + 6 + four 0s = 12 runs ("11+")
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "WD")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "NB")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "4")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("outcome", "6")).statusCode());
        assertEquals(200, postJson("/api/matches/" + matchId + "/simulate", adminToken, Map.of("count", 4, "outcome", "0")).statusCode());

        JsonNode lb2Event = leaderboardEvents.poll(3, TimeUnit.SECONDS);
        assertNotNull(lb2Event, "Expected WS leaderboard push after over 2 completed");
        assertEquals("Ananya", lb2Event.get("leaderboard").get(0).get("name").asText());
        assertEquals(20, lb2Event.get("leaderboard").get(0).get("points").asInt());
        assertEquals(2, lb2Event.get("leaderboard").get(0).get("exactHits").asInt());

        // REST leaderboard matches WS push
        HttpResponse<String> lbResp = get("/api/matches/" + matchId + "/leaderboard", null);
        assertEquals(200, lbResp.statusCode());
        JsonNode restLb = objectMapper.readTree(lbResp.body()).get("leaderboard");
        assertEquals(20, restLb.get(0).get("points").asInt());

        // /predictions/me returns Ananya's scored predictions
        HttpResponse<String> myResp = get("/api/matches/" + matchId + "/predictions/me", tokenA);
        assertEquals(200, myResp.statusCode());
        JsonNode mine = objectMapper.readTree(myResp.body()).get("predictions");
        assertEquals(2, mine.size());
        assertEquals("SCORED", mine.get(0).get("status").asText());
        assertEquals(12, mine.get(1).get("actualRuns").asInt());
        assertEquals("11+", mine.get(1).get("actualBucket").asText());

        ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
    }

    private String signupFan(String email, String name) throws Exception {
        HttpResponse<String> resp = postJson("/api/auth/signup", null, Map.of(
                "email", email,
                "password", "Password123!",
                "name", name
        ));
        assertEquals(201, resp.statusCode(), "signup failed: " + resp.body());
        return objectMapper.readTree(resp.body()).get("token").asText();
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

    private HttpResponse<String> get(String path, String bearerToken) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .GET();
        if (bearerToken != null) {
            b.header("Authorization", "Bearer " + bearerToken);
        }
        return httpClient.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }
}
