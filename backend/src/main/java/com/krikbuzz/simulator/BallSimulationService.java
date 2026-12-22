package com.krikbuzz.simulator;

import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallDtos.SimulateResponse;
import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.BallEventPublisher;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.ExtraType;
import com.krikbuzz.match.Lineups;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.match.MatchSummaryDto;
import com.krikbuzz.match.ScoreboardCalculator;
import com.krikbuzz.seed.DataSeeder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class BallSimulationService {

    private static final List<String> WICKET_TYPES = List.of("bowled", "caught", "lbw", "caught behind");

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final BallEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;

    public BallSimulationService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            BallEventPublisher eventPublisher,
            TransactionTemplate transactionTemplate
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = transactionTemplate;
    }

    public SimulateResponse simulateBalls(String matchId, int count, String outcomeOverride) {
        List<BallDto> generated = new ArrayList<>(count);
        MatchSummaryDto latestMatch = null;
        for (int i = 0; i < count; i++) {
            SimulatedResult result = simulateSingleBallInTx(matchId, outcomeOverride);
            generated.add(result.ball());
            latestMatch = result.match();
            // Publish ONLY AFTER the DB transaction has committed so reconnecting clients can read it.
            eventPublisher.onBallCommitted(
                    result.ball(),
                    result.overCompleted(),
                    result.inningsCompleted(),
                    result.matchCompleted()
            );
        }
        return new SimulateResponse(generated, latestMatch);
    }

    /**
     * Used by the background simulator to advance innings break / completed match after a pause
     * without requiring an HTTP caller.
     */
    public boolean transitionBreakOrResetIfNeeded(String matchId) {
        Boolean changed = transactionTemplate.execute(status -> {
            MatchEntity match = matchRepository.findByIdForUpdate(matchId).orElse(null);
            if (match == null) {
                return false;
            }
            if ("INNINGS_BREAK".equals(match.getStatus())) {
                startSecondInnings(match);
                matchRepository.save(match);
                return true;
            }
            if ("COMPLETED".equals(match.getStatus()) && DataSeeder.DEMO_MATCH_ID.equals(match.getId())) {
                startNewCycle(match);
                matchRepository.save(match);
                return true;
            }
            return false;
        });
        return Boolean.TRUE.equals(changed);
    }

    private SimulatedResult simulateSingleBallInTx(String matchId, String outcomeOverride) {
        return transactionTemplate.execute(txStatus -> {
            MatchEntity match = matchRepository.findByIdForUpdate(matchId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

            // Ensure lineups exist for legacy rows migrated from V1
            if (match.getStriker() == null || match.getNonStriker() == null || match.getCurrentBowler() == null) {
                match.initLineupForBattingTeam(match.getBattingTeam());
            }

            if ("INNINGS_BREAK".equals(match.getStatus())) {
                startSecondInnings(match);
            } else if ("COMPLETED".equals(match.getStatus())) {
                if (DataSeeder.DEMO_MATCH_ID.equals(match.getId())) {
                    startNewCycle(match);
                } else {
                    throw new ApiException(HttpStatus.CONFLICT, "Match is already completed: " + matchId);
                }
            }

            Outcome outcome = outcomeOverride == null || outcomeOverride.isBlank()
                    ? pickRandomOutcome()
                    : parseOutcome(outcomeOverride);

            int legalBallsBefore = match.getLegalBalls();
            int overNumber = ScoreboardCalculator.overNumberForDelivery(legalBallsBefore);
            boolean isLegal = outcome.extraType().isLegalDelivery();
            int legalBallsAfter = isLegal ? legalBallsBefore + 1 : legalBallsBefore;
            int ballInOver = ScoreboardCalculator.ballInOver(legalBallsBefore, legalBallsAfter, isLegal);

            int totalRunsAfter = match.getTotalRuns() + outcome.runsBatter() + outcome.runsExtras();
            int wicketsAfter = match.getWickets() + (outcome.wicket() ? 1 : 0);
            int nextSeq = match.getLastSeq() + 1;

            String batter = match.getStriker();
            String bowler = match.getCurrentBowler();
            String dismissedPlayer = outcome.wicket() ? batter : null;
            String oversAfter = ScoreboardCalculator.formatOvers(legalBallsAfter);
            double runRateAfter = ScoreboardCalculator.calculateRunRate(totalRunsAfter, legalBallsAfter);

            match.setLastSeq(nextSeq);
            match.setTotalRuns(totalRunsAfter);
            match.setWickets(wicketsAfter);
            match.setLegalBalls(legalBallsAfter);

            // Handle wicket replacement
            if (outcome.wicket()) {
                List<String> batters = Lineups.battersFor(match.getBattingTeam());
                int nextIdx = match.getBattingOrderIdx();
                if (nextIdx < batters.size()) {
                    match.setStriker(batters.get(nextIdx));
                    match.setBattingOrderIdx(nextIdx + 1);
                }
            } else if (ScoreboardCalculator.shouldSwapStrikeForRuns(
                    outcome.runsBatter(), outcome.runsExtras(), outcome.extraType())) {
                swapStrike(match);
            }

            boolean overCompleted = ScoreboardCalculator.isOverCompleted(legalBallsAfter, isLegal);
            if (overCompleted) {
                swapStrike(match);
                List<String> bowlers = Lineups.bowlersFor(match.bowlingTeam());
                int nextBowlerIdx = (match.getBowlerIdx() + 1) % bowlers.size();
                match.setBowlerIdx(nextBowlerIdx);
                match.setCurrentBowler(bowlers.get(nextBowlerIdx));
            }

            boolean targetReached = match.getCurrentInnings() == 2
                    && match.getTargetRuns() != null
                    && totalRunsAfter >= match.getTargetRuns();
            boolean allOut = wicketsAfter >= 10;
            boolean oversFinished = legalBallsAfter >= match.getTotalOvers() * 6;
            boolean inningsCompleted = targetReached || allOut || oversFinished;
            boolean matchCompleted = false;

            if (inningsCompleted) {
                if (match.getCurrentInnings() == 1) {
                    match.setTargetRuns(totalRunsAfter + 1);
                    match.setStatus("INNINGS_BREAK");
                } else {
                    matchCompleted = true;
                    match.setStatus("COMPLETED");
                    match.setMatchResult(computeMatchResult(match, totalRunsAfter, wicketsAfter));
                }
            }

            BallEntity ball = new BallEntity(
                    match.getId(),
                    nextSeq,
                    match.getCycle(),
                    match.getCurrentInnings(),
                    overNumber,
                    ballInOver,
                    batter,
                    bowler,
                    outcome.runsBatter(),
                    outcome.runsExtras(),
                    outcome.extraType(),
                    isLegal,
                    outcome.wicket(),
                    outcome.wicketType(),
                    dismissedPlayer,
                    totalRunsAfter,
                    wicketsAfter,
                    legalBallsAfter,
                    oversAfter,
                    runRateAfter,
                    null,
                    Instant.now()
            );
            ballRepository.save(ball);
            matchRepository.save(match);

            BallDto ballDto = BallDto.from(ball, match.getBattingTeam(), match.getTargetRuns(), match.getStatus());
            return new SimulatedResult(ballDto, MatchSummaryDto.from(match), overCompleted, inningsCompleted, matchCompleted);
        });
    }

    private void startSecondInnings(MatchEntity match) {
        String chasingTeam = match.bowlingTeam();
        match.setBattingTeam(chasingTeam);
        match.setCurrentInnings(2);
        match.setTotalRuns(0);
        match.setWickets(0);
        match.setLegalBalls(0);
        match.setStatus("LIVE");
        match.initLineupForBattingTeam(chasingTeam);
    }

    private void startNewCycle(MatchEntity match) {
        // Note: lastSeq is intentionally NEVER reset so connected clients always see strictly increasing seq.
        match.setCycle(match.getCycle() + 1);
        match.setBattingTeam(match.getTeamA());
        match.setCurrentInnings(1);
        match.setTargetRuns(null);
        match.setTotalRuns(0);
        match.setWickets(0);
        match.setLegalBalls(0);
        match.setMatchResult(null);
        match.setStatus("LIVE");
        match.initLineupForBattingTeam(match.getTeamA());
    }

    private String computeMatchResult(MatchEntity match, int chasingRuns, int chasingWickets) {
        int target = match.getTargetRuns() == null ? 0 : match.getTargetRuns();
        int firstInningsScore = target - 1;
        if (chasingRuns >= target) {
            int wicketsLeft = Math.max(0, 10 - chasingWickets);
            return match.getBattingTeam() + " won by " + wicketsLeft + " wickets";
        }
        if (chasingRuns == firstInningsScore) {
            return "Match tied";
        }
        return match.bowlingTeam() + " won by " + (firstInningsScore - chasingRuns) + " runs";
    }

    private void swapStrike(MatchEntity match) {
        String tmp = match.getStriker();
        match.setStriker(match.getNonStriker());
        match.setNonStriker(tmp);
    }

    private Outcome pickRandomOutcome() {
        int r = ThreadLocalRandom.current().nextInt(100);
        if (r < 30) {
            return new Outcome(0, 0, ExtraType.NONE, false, null);
        } else if (r < 60) {
            return new Outcome(1, 0, ExtraType.NONE, false, null);
        } else if (r < 70) {
            return new Outcome(2, 0, ExtraType.NONE, false, null);
        } else if (r < 72) {
            return new Outcome(3, 0, ExtraType.NONE, false, null);
        } else if (r < 84) {
            return new Outcome(4, 0, ExtraType.NONE, false, null);
        } else if (r < 89) {
            return new Outcome(6, 0, ExtraType.NONE, false, null);
        } else if (r < 94) {
            String wicketType = WICKET_TYPES.get(ThreadLocalRandom.current().nextInt(WICKET_TYPES.size()));
            return new Outcome(0, 0, ExtraType.NONE, true, wicketType);
        } else if (r < 97) {
            return new Outcome(0, 1, ExtraType.WIDE, false, null);
        } else if (r < 99) {
            return new Outcome(0, 1, ExtraType.NO_BALL, false, null);
        } else {
            return new Outcome(0, 1, ExtraType.LEG_BYE, false, null);
        }
    }

    public static Outcome parseOutcome(String raw) {
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "0", "DOT" -> new Outcome(0, 0, ExtraType.NONE, false, null);
            case "1" -> new Outcome(1, 0, ExtraType.NONE, false, null);
            case "2" -> new Outcome(2, 0, ExtraType.NONE, false, null);
            case "3" -> new Outcome(3, 0, ExtraType.NONE, false, null);
            case "4" -> new Outcome(4, 0, ExtraType.NONE, false, null);
            case "6" -> new Outcome(6, 0, ExtraType.NONE, false, null);
            case "W", "WICKET" -> new Outcome(0, 0, ExtraType.NONE, true, "bowled");
            case "WD", "WIDE" -> new Outcome(0, 1, ExtraType.WIDE, false, null);
            case "NB", "NO_BALL" -> new Outcome(0, 1, ExtraType.NO_BALL, false, null);
            case "B", "BYE" -> new Outcome(0, 1, ExtraType.BYE, false, null);
            case "LB", "LEG_BYE" -> new Outcome(0, 1, ExtraType.LEG_BYE, false, null);
            default -> throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid outcome '" + raw + "'. Allowed: 0, 1, 2, 3, 4, 6, W, WD, NB, B, LB"
            );
        };
    }

    public record Outcome(int runsBatter, int runsExtras, ExtraType extraType, boolean wicket, String wicketType) {
    }

    private record SimulatedResult(
            BallDto ball,
            MatchSummaryDto match,
            boolean overCompleted,
            boolean inningsCompleted,
            boolean matchCompleted
    ) {
    }
}
