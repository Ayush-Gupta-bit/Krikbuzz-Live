package com.krikbuzz;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase2BallsAndSimulatorTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchRepository matchRepository;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "admin@krikbuzz.live",
                                "password", "Admin@12345"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token").asText();
    }

    @Test
    void simulatesExactSequenceExtrasWicketsAndSupportsSinceReplay() throws Exception {
        String matchId = "test-seq-match";
        if (!matchRepository.existsById(matchId)) {
            matchRepository.save(new MatchEntity(
                    matchId, "IND vs AUS - Test", "IND", "AUS", "IND",
                    "LIVE", 1, 1, null, 0, 0, 0, 0, Instant.now()
            ));
        }

        // 1) Wide before first legal ball: runs=1, legalBalls=0, overs="0.0", runRate=0.0
        mockMvc.perform(post("/api/matches/" + matchId + "/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("outcome", "WD"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].seq").value(1))
                .andExpect(jsonPath("$.balls[0].extraType").value("WIDE"))
                .andExpect(jsonPath("$.balls[0].isLegal").value(false))
                .andExpect(jsonPath("$.balls[0].scoreboard.runs").value(1))
                .andExpect(jsonPath("$.balls[0].scoreboard.legalBalls").value(0))
                .andExpect(jsonPath("$.balls[0].scoreboard.overs").value("0.0"))
                .andExpect(jsonPath("$.balls[0].scoreboard.runRate").value(0.0));

        // 2) Four (legal ball 1): runs=5, overs="0.1", runRate=30.0
        mockMvc.perform(post("/api/matches/" + matchId + "/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("outcome", "4"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].seq").value(2))
                .andExpect(jsonPath("$.balls[0].isLegal").value(true))
                .andExpect(jsonPath("$.balls[0].scoreboard.runs").value(5))
                .andExpect(jsonPath("$.balls[0].scoreboard.overs").value("0.1"))
                .andExpect(jsonPath("$.balls[0].scoreboard.runRate").value(30.0));

        // 3) No-ball: runs=6, legalBalls still 1, overs="0.1"
        mockMvc.perform(post("/api/matches/" + matchId + "/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("outcome", "NB"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].seq").value(3))
                .andExpect(jsonPath("$.balls[0].isLegal").value(false))
                .andExpect(jsonPath("$.balls[0].scoreboard.runs").value(6))
                .andExpect(jsonPath("$.balls[0].scoreboard.overs").value("0.1"));

        // 4) Wicket (legal ball 2): wickets=1, overs="0.2"
        mockMvc.perform(post("/api/matches/" + matchId + "/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("outcome", "W"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].seq").value(4))
                .andExpect(jsonPath("$.balls[0].isWicket").value(true))
                .andExpect(jsonPath("$.balls[0].dismissedPlayer").isNotEmpty())
                .andExpect(jsonPath("$.balls[0].scoreboard.wickets").value(1))
                .andExpect(jsonPath("$.balls[0].scoreboard.overs").value("0.2"));

        // 5) Complete the 1-over innings with 4 more dots (count=4) -> INNINGS_BREAK, targetRuns=7
        mockMvc.perform(post("/api/matches/" + matchId + "/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("count", 4, "outcome", "0"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls", hasSize(4)))
                .andExpect(jsonPath("$.match.status").value("INNINGS_BREAK"))
                .andExpect(jsonPath("$.match.overs").value("1.0"))
                .andExpect(jsonPath("$.match.targetRuns").value(7))
                .andExpect(jsonPath("$.match.runRate").value(6.0));

        // 6) Replay endpoint ?since=2 returns strictly seq 3..8 in ascending order
        MvcResult replayResult = mockMvc.perform(get("/api/matches/" + matchId + "/balls?since=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls", hasSize(6)))
                .andReturn();

        JsonNode balls = objectMapper.readTree(replayResult.getResponse().getContentAsString()).get("balls");
        int prevSeq = 2;
        for (JsonNode ball : balls) {
            int seq = ball.get("seq").asInt();
            assertTrue(seq > prevSeq, "Expected strictly increasing seq");
            assertEquals("ball", ball.get("type").asText());
            prevSeq = seq;
        }
        assertEquals(8, prevSeq);

        // 7) Negative since -> 400
        mockMvc.perform(get("/api/matches/" + matchId + "/balls?since=-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownMatchReturns404() throws Exception {
        mockMvc.perform(get("/api/matches/does-not-exist/balls?since=0"))
                .andExpect(status().isNotFound());
    }
}
