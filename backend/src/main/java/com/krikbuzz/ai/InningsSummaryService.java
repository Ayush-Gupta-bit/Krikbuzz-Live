package com.krikbuzz.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.AiDtos.InningsSummaryDto;
import com.krikbuzz.ai.MatchFactsBuilder.MatchFacts;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.websocket.WsSessionRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * G2: Generates and persists a 3-highlight innings summary asynchronously when an innings finishes.
 */
@Service
public class InningsSummaryService {

    private static final Logger log = LoggerFactory.getLogger(InningsSummaryService.class);

    private static final String SYSTEM_PROMPT = """
            You are a cricket analyst summarizing a completed innings.
            Using ONLY the JSON facts provided, return EXACTLY 3 crisp highlight bullets (no invented numbers).
            Respond with ONLY JSON: {"highlights": ["...", "...", "..."]}
            """;

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final InningsSummaryRepository summaryRepository;
    private final MatchFactsBuilder factsBuilder;
    private final LlmClient llmClient;
    private final WsSessionRegistry wsSessionRegistry;
    private final ObjectMapper objectMapper;

    public InningsSummaryService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            InningsSummaryRepository summaryRepository,
            MatchFactsBuilder factsBuilder,
            LlmClient llmClient,
            WsSessionRegistry wsSessionRegistry,
            ObjectMapper objectMapper
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.summaryRepository = summaryRepository;
        this.factsBuilder = factsBuilder;
        this.llmClient = llmClient;
        this.wsSessionRegistry = wsSessionRegistry;
        this.objectMapper = objectMapper;
    }

    @Async("aiExecutor")
    public void generateAndBroadcastAsync(String matchId, int cycle, int innings) {
        try {
            if (summaryRepository.existsByMatchIdAndCycleAndInnings(matchId, cycle, innings)) {
                return;
            }
            MatchEntity match = matchRepository.findById(matchId).orElse(null);
            if (match == null) {
                return;
            }
            List<BallEntity> inningsBalls = ballRepository
                    .findByMatchIdAndCycleAndInningsOrderBySeqAsc(matchId, cycle, innings);
            if (inningsBalls.isEmpty()) {
                return;
            }

            MatchFacts facts = factsBuilder.build(match, inningsBalls);
            List<String> highlights = generateHighlights(facts, innings, inningsBalls);
            String highlightsJson = objectMapper.writeValueAsString(highlights);
            Instant now = Instant.now();

            saveQuietly(new InningsSummaryEntity(
                    UUID.randomUUID().toString(),
                    matchId,
                    cycle,
                    innings,
                    highlightsJson,
                    now
            ));

            InningsSummaryDto dto = new InningsSummaryDto(
                    "innings_summary", matchId, cycle, innings, highlights, now
            );
            wsSessionRegistry.broadcastEvent(matchId, objectMapper.writeValueAsString(dto));
            log.info("Published innings summary for match={} cycle={} inn={}", matchId, cycle, innings);
        } catch (Exception ex) {
            log.warn("Failed to generate innings summary match={} inn={}: {}", matchId, innings, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<InningsSummaryDto> getSummaries(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        List<InningsSummaryEntity> entities = summaryRepository
                .findByMatchIdAndCycleOrderByInningsAsc(matchId, match.getCycle());
        List<InningsSummaryDto> dtos = new ArrayList<>(entities.size());
        for (InningsSummaryEntity e : entities) {
            try {
                List<String> highlights = objectMapper.readValue(
                        e.getHighlightsJson(), new TypeReference<>() {}
                );
                dtos.add(new InningsSummaryDto(
                        "innings_summary", e.getMatchId(), e.getCycle(), e.getInnings(), highlights, e.getCreatedAt()
                ));
            } catch (Exception ex) {
                log.warn("Failed to deserialize highlights for summary {}: {}", e.getId(), ex.getMessage());
            }
        }
        return dtos;
    }

    private List<String> generateHighlights(MatchFacts facts, int innings, List<BallEntity> inningsBalls) {
        if (llmClient.isConfigured()) {
            try {
                String factsJson = objectMapper.writeValueAsString(facts);
                Optional<String> raw = llmClient.generate(SYSTEM_PROMPT, "Innings facts: " + factsJson, true);
                if (raw.isPresent()) {
                    JsonNode arr = objectMapper.readTree(raw.get()).path("highlights");
                    if (arr.isArray() && arr.size() == 3) {
                        return List.of(arr.get(0).asText(), arr.get(1).asText(), arr.get(2).asText());
                    }
                }
            } catch (Exception ex) {
                log.debug("Innings summary LLM fallback triggered: {}", ex.getMessage());
            }
        }

        BallEntity last = inningsBalls.get(inningsBalls.size() - 1);
        String team = innings == 1 ? facts.teamA() : facts.teamB();

        String h1 = team + " finished innings " + innings + " at " + last.getTotalRunsAfter() + "/"
                + last.getWicketsAfter() + " in " + last.getOversAfter() + " overs (RR "
                + last.getRunRateAfter() + ").";

        String h2 = facts.topScorer() != null
                ? facts.topScorer().batter() + " led the batting with " + facts.topScorer().runs()
                        + " runs off " + facts.topScorer().ballsFaced() + " balls ("
                        + facts.totalFours() + " fours, " + facts.totalSixes() + " sixes in the innings)."
                : "Total boundaries in the innings: " + facts.totalFours() + " fours and " + facts.totalSixes() + " sixes.";

        String h3 = facts.topWicketTaker() != null
                ? facts.topWicketTaker().bowler() + " topped the bowling with " + facts.topWicketTaker().wickets()
                        + " wicket(s) for " + facts.topWicketTaker().runsConceded() + " runs ("
                        + facts.extras().total() + " extras conceded)."
                : "No wickets fell in the innings (" + facts.extras().total() + " extras conceded).";

        return List.of(h1, h2, h3);
    }

    @Transactional
    protected void saveQuietly(InningsSummaryEntity entity) {
        try {
            summaryRepository.save(entity);
        } catch (DataIntegrityViolationException ignored) {
            // Already generated concurrently
        }
    }
}
