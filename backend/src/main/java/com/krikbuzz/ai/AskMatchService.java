package com.krikbuzz.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.AiDtos.AskResponse;
import com.krikbuzz.ai.MatchFactsBuilder.BatterStat;
import com.krikbuzz.ai.MatchFactsBuilder.BowlerStat;
import com.krikbuzz.ai.MatchFactsBuilder.MatchFacts;
import com.krikbuzz.ai.MatchFactsBuilder.RecentBallFact;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grounded Q&A over stored match data only (M6b).
 * Never invents numbers and explicitly refuses out-of-scope questions.
 */
@Service
public class AskMatchService {

    private static final Logger log = LoggerFactory.getLogger(AskMatchService.class);

    private static final String SYSTEM_PROMPT = """
            You are "Ask the match", a strictly factual cricket match assistant.
            You are given a JSON fact sheet computed directly from the match database.
            STRICT RULES:
            - Answer using ONLY the exact numbers, names, and facts present in the JSON.
            - NEVER invent statistics, weather, stadium capacity, player biographies, career totals, umpires, pitch reports, or predictions.
            - If the JSON does NOT contain the answer, politely refuse and say you cannot answer that from the stored match data.
            - Keep answers crisp (1-3 sentences).
            Respond with ONLY JSON: {"answer": "...", "grounded": true|false}
            """;

    private static final Pattern OUT_OF_SCOPE = Pattern.compile(
            "\\b(weather|rain|temperature|forecast|stadium|capacity|crowd|attendance|umpire|referee|"
                    + "coach|wife|age|born|birthday|salary|net worth|career|world cup|ipl|next ball|"
                    + "who will win|predict|prediction|odds|bet|pitch report|coin toss|toss|venue|city|country)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final MatchFactsBuilder factsBuilder;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public AskMatchService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            MatchFactsBuilder factsBuilder,
            LlmClient llmClient,
            ObjectMapper objectMapper
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.factsBuilder = factsBuilder;
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public AskResponse ask(String matchId, String question) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        List<BallEntity> cycleBalls = ballRepository.findByMatchIdAndCycleOrderBySeqAsc(matchId, match.getCycle());
        MatchFacts facts = factsBuilder.build(match, cycleBalls);
        String q = question.trim();

        // Try configured LLM strictly grounded on the computed JSON facts.
        if (llmClient.isConfigured()) {
            try {
                String factsJson = objectMapper.writeValueAsString(facts);
                String userPrompt = "Match data JSON:\n" + factsJson + "\n\nQuestion: " + q;
                Optional<String> raw = llmClient.generate(SYSTEM_PROMPT, userPrompt, true);
                if (raw.isPresent()) {
                    JsonNode json = objectMapper.readTree(stripCodeFences(raw.get()));
                    String answer = json.path("answer").asText(null);
                    boolean grounded = json.path("grounded").asBoolean(true);
                    if (answer != null && !answer.isBlank()) {
                        return new AskResponse(answer.trim(), grounded);
                    }
                }
            } catch (Exception ex) {
                log.warn("LLM Ask-the-match failed, falling back to deterministic answerer: {}", ex.getMessage());
            }
        }

        return deterministicAnswer(facts, q);
    }

    AskResponse deterministicAnswer(MatchFacts facts, String question) {
        String q = question.toLowerCase(Locale.ROOT);

        // Hard refusal guardrail for questions the stored match data cannot answer.
        if (OUT_OF_SCOPE.matcher(q).find()) {
            return new AskResponse(
                    "I cannot answer that from the stored match data. I only have ball-by-ball match stats such as score, overs, run rate, top scorer, wickets, extras, and boundaries.",
                    false
            );
        }

        if (facts.totalDeliveries() == 0) {
            return new AskResponse(
                    "No deliveries have been bowled yet in " + facts.title() + " (score is 0/0 in 0.0 overs).",
                    true
            );
        }

        if (q.contains("top scorer") || q.contains("highest scorer") || q.contains("most runs") || q.contains("leading scorer")) {
            BatterStat top = facts.topScorer();
            if (top == null) {
                return new AskResponse("No batter has scored a run yet in the stored match data.", true);
            }
            return new AskResponse(
                    top.batter() + " is the top scorer with " + top.runs() + " runs off " + top.ballsFaced()
                            + " balls (" + top.fours() + " fours, " + top.sixes() + " sixes, SR " + top.strikeRate() + ").",
                    true
            );
        }

        if (q.contains("most wickets") || q.contains("top wicket") || q.contains("leading wicket") || q.contains("best bowler")) {
            BowlerStat top = facts.topWicketTaker();
            if (top == null) {
                return new AskResponse("No wickets have fallen yet in the stored match data.", true);
            }
            return new AskResponse(
                    top.bowler() + " is the top wicket-taker with " + top.wickets() + " wicket(s) for "
                            + top.runsConceded() + " runs in " + top.overs() + " overs (economy " + top.economy() + ").",
                    true
            );
        }

        if (q.contains("extra") || q.contains("wide") || q.contains("no-ball") || q.contains("no ball") || q.contains("bye")) {
            var ex = facts.extras();
            return new AskResponse(
                    "Total extras: " + ex.total() + " (wides: " + ex.wides() + ", no-balls: " + ex.noBalls()
                            + ", byes: " + ex.byes() + ", leg-byes: " + ex.legByes() + ").",
                    true
            );
        }

        if (q.contains("six") || q.contains("four") || q.contains("boundar")) {
            return new AskResponse(
                    "There have been " + facts.totalFours() + " four(s) and " + facts.totalSixes()
                            + " six(es) recorded so far (" + (facts.totalFours() + facts.totalSixes()) + " total boundaries).",
                    true
            );
        }

        if (q.contains("last ball") || q.contains("recent") || q.contains("previous ball")) {
            List<RecentBallFact> recent = facts.recentBalls();
            RecentBallFact last = recent.get(recent.size() - 1);
            String desc = last.wicket()
                    ? "WICKET (" + last.wicketType() + ")"
                    : last.runs() + " run(s)" + ("NONE".equals(last.extraType()) ? "" : " [" + last.extraType() + "]");
            return new AskResponse(
                    "Last ball (" + last.overBall() + "): " + last.bowler() + " to " + last.batter() + " — " + desc
                            + ". Score: " + facts.battingTeam() + " " + facts.runs() + "/" + facts.wickets() + ".",
                    true
            );
        }

        if (q.contains("wicket")) {
            if (facts.fallOfWickets().isEmpty()) {
                return new AskResponse("No wickets have fallen yet in the stored match data.", true);
            }
            String summary = facts.fallOfWickets().stream()
                    .map(w -> w.dismissed() + " (" + w.wicketType() + " b " + w.bowler() + " at " + w.scoreAtFall() + ")")
                    .reduce((a, b) -> a + "; " + b)
                    .orElse("");
            return new AskResponse(
                    facts.fallOfWickets().size() + " wicket(s) have fallen: " + summary + ".",
                    true
            );
        }

        if (q.contains("target") || q.contains("need") || q.contains("result") || q.contains("who won")) {
            if (facts.matchResult() != null) {
                return new AskResponse("Match result: " + facts.matchResult() + ".", true);
            }
            if (facts.targetRuns() != null) {
                int needed = Math.max(0, facts.targetRuns() - facts.runs());
                return new AskResponse(
                        facts.battingTeam() + " is chasing " + facts.targetRuns() + " and currently has "
                                + facts.runs() + "/" + facts.wickets() + " (" + needed + " runs needed).",
                        true
                );
            }
            return new AskResponse(
                    "No target has been set yet; innings 1 is in progress (" + facts.battingTeam() + " "
                            + facts.runs() + "/" + facts.wickets() + " in " + facts.overs() + " overs).",
                    true
            );
        }

        if (q.contains("score") || q.contains("run rate") || q.contains("over") || q.contains("status")) {
            return new AskResponse(
                    facts.battingTeam() + " are " + facts.runs() + "/" + facts.wickets() + " in "
                            + facts.overs() + " overs (run rate " + facts.runRate() + ", status: " + facts.status() + ").",
                    true
            );
        }

        // Check if the user asked about a specific batter or bowler present in stored data.
        for (BatterStat b : facts.battingCard()) {
            String lastName = b.batter().substring(b.batter().lastIndexOf(' ') + 1).toLowerCase(Locale.ROOT);
            if (q.contains(b.batter().toLowerCase(Locale.ROOT)) || (lastName.length() >= 3 && q.contains(lastName))) {
                return new AskResponse(
                        b.batter() + " has scored " + b.runs() + " runs off " + b.ballsFaced()
                                + " balls (" + b.fours() + " fours, " + b.sixes() + " sixes, SR " + b.strikeRate()
                                + ", " + b.dismissal() + ").",
                        true
                );
            }
        }
        for (BowlerStat bw : facts.bowlingCard()) {
            String lastName = bw.bowler().substring(bw.bowler().lastIndexOf(' ') + 1).toLowerCase(Locale.ROOT);
            if (q.contains(bw.bowler().toLowerCase(Locale.ROOT)) || (lastName.length() >= 3 && q.contains(lastName))) {
                return new AskResponse(
                        bw.bowler() + " has bowled " + bw.overs() + " overs, taking " + bw.wickets()
                                + " wicket(s) for " + bw.runsConceded() + " runs (economy " + bw.economy() + ").",
                        true
                );
            }
        }

        // Anything unrecognized is safely refused rather than guessed.
        return new AskResponse(
                "I cannot answer that from the stored match data. Try asking about the score, run rate, top scorer, top wicket-taker, wickets, boundaries, extras, target, or last ball.",
                false
        );
    }

    private static String stripCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return trimmed;
    }
}
