package com.krikbuzz.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.AiDtos.CommentaryWsEvent;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.ExtraType;
import com.krikbuzz.websocket.WsSessionRegistry;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates one line of grounded cricket commentary asynchronously for every delivery.
 * Runs on aiExecutor so it NEVER blocks the live WebSocket ball feed.
 */
@Service
public class CommentaryService {

    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private static final String SYSTEM_PROMPT = """
            You are a concise, lively cricket commentator.
            Write EXACTLY ONE short sentence (max 22 words) describing ONLY the delivery JSON provided.
            STRICT RULES:
            - Do NOT invent fielders, stadium names, bowling speeds, pitch conditions, crowd details, or past stats.
            - Use ONLY the batter, bowler, runs, extraType, wicketType, overs, and score from the JSON.
            - Output plain text only (no quotes, no markdown).
            """;

    private final LlmClient llmClient;
    private final BallRepository ballRepository;
    private final WsSessionRegistry wsSessionRegistry;
    private final ObjectMapper objectMapper;

    public CommentaryService(
            LlmClient llmClient,
            BallRepository ballRepository,
            WsSessionRegistry wsSessionRegistry,
            ObjectMapper objectMapper
    ) {
        this.llmClient = llmClient;
        this.ballRepository = ballRepository;
        this.wsSessionRegistry = wsSessionRegistry;
        this.objectMapper = objectMapper;
    }

    @Async("aiExecutor")
    public void generateAndBroadcastAsync(BallDto ball) {
        try {
            String commentary = generateCommentary(ball);
            persistCommentary(ball.matchId(), ball.seq(), commentary);
            String json = objectMapper.writeValueAsString(
                    CommentaryWsEvent.of(ball.matchId(), ball.seq(), commentary)
            );
            wsSessionRegistry.broadcastEvent(ball.matchId(), json);
        } catch (Exception ex) {
            log.warn("Async commentary failed for match={} seq={}: {}", ball.matchId(), ball.seq(), ex.getMessage());
        }
    }

    String generateCommentary(BallDto ball) {
        try {
            String ballJson = objectMapper.writeValueAsString(Map.of(
                    "overs", ball.scoreboard().overs(),
                    "batter", ball.batter(),
                    "bowler", ball.bowler(),
                    "runsBatter", ball.runsBatter(),
                    "runsExtras", ball.runsExtras(),
                    "extraType", ball.extraType().name(),
                    "isWicket", ball.isWicket(),
                    "wicketType", ball.wicketType() == null ? "" : ball.wicketType(),
                    "score", ball.scoreboard().runs() + "/" + ball.scoreboard().wickets(),
                    "battingTeam", ball.scoreboard().battingTeam()
            ));
            Optional<String> aiLine = llmClient.generate(SYSTEM_PROMPT, "Delivery: " + ballJson, false);
            if (aiLine.isPresent()) {
                return sanitizeOneLine(aiLine.get());
            }
        } catch (Exception ex) {
            log.debug("LLM commentary fallback triggered: {}", ex.getMessage());
        }
        return deterministicFallback(ball);
    }

    @Transactional
    protected void persistCommentary(String matchId, int seq, String commentary) {
        ballRepository.findByMatchIdAndSeq(matchId, seq).ifPresent(entity -> {
            entity.setCommentary(commentary);
            ballRepository.save(entity);
        });
    }

    public static String deterministicFallback(BallDto ball) {
        String score = ball.scoreboard().battingTeam() + " "
                + ball.scoreboard().runs() + "/" + ball.scoreboard().wickets()
                + " (" + ball.scoreboard().overs() + ")";

        if (ball.isWicket()) {
            String how = ball.wicketType() == null ? "out" : ball.wicketType();
            return "WICKET! " + ball.bowler() + " gets " + ball.batter() + " (" + how + "). " + score + ".";
        }
        ExtraType extra = ball.extraType();
        if (extra == ExtraType.WIDE) {
            return ball.bowler() + " bowls a wide to " + ball.batter() + " (+" + ball.runsExtras() + "). " + score + ".";
        }
        if (extra == ExtraType.NO_BALL) {
            return "No-ball from " + ball.bowler() + " to " + ball.batter() + ", " + ball.runs() + " run(s) added. " + score + ".";
        }
        if (extra == ExtraType.BYE || extra == ExtraType.LEG_BYE) {
            return ball.runsExtras() + " " + extra.name().toLowerCase().replace('_', '-')
                    + " off " + ball.bowler() + " to " + ball.batter() + ". " + score + ".";
        }
        return switch (ball.runsBatter()) {
            case 6 -> "SIX! " + ball.batter() + " launches " + ball.bowler() + " over the rope. " + score + ".";
            case 4 -> "FOUR! " + ball.batter() + " finds the boundary off " + ball.bowler() + ". " + score + ".";
            case 0 -> "Dot ball — " + ball.bowler() + " keeps " + ball.batter() + " quiet. " + score + ".";
            case 1 -> ball.batter() + " takes a single off " + ball.bowler() + ". " + score + ".";
            default -> ball.batter() + " collects " + ball.runsBatter() + " runs off " + ball.bowler() + ". " + score + ".";
        };
    }

    private static String sanitizeOneLine(String raw) {
        String single = raw.replaceAll("\\s+", " ").trim();
        if (single.startsWith("\"") && single.endsWith("\"") && single.length() > 1) {
            single = single.substring(1, single.length() - 1).trim();
        }
        return single.length() > 220 ? single.substring(0, 217) + "..." : single;
    }
}
