package com.krikbuzz.ai;

import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.ExtraType;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.ScoreboardCalculator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Computes exact match statistics strictly from stored database rows.
 * Neither commentary nor Ask-the-Match ever asks the LLM to do arithmetic.
 */
@Component
public class MatchFactsBuilder {

    public MatchFacts build(MatchEntity match, List<BallEntity> cycleBalls) {
        Map<String, MutableBatter> batters = new LinkedHashMap<>();
        Map<String, MutableBowler> bowlers = new LinkedHashMap<>();
        List<WicketRecord> wickets = new ArrayList<>();
        Map<Integer, MutableInnings> inningsMap = new LinkedHashMap<>();

        int wides = 0;
        int noBalls = 0;
        int byes = 0;
        int legByes = 0;
        int totalFours = 0;
        int totalSixes = 0;

        for (BallEntity b : cycleBalls) {
            int totalBallRuns = b.getRunsBatter() + b.getRunsExtras();
            MutableInnings inn = inningsMap.computeIfAbsent(
                    b.getInnings(),
                    num -> new MutableInnings(num, num == 1 ? match.getTeamA() : match.getTeamB())
            );
            inn.runs = b.getTotalRunsAfter();
            inn.wickets = b.getWicketsAfter();
            inn.legalBalls = b.getLegalBallsAfter();
            inn.ballCount++;

            MutableBatter bat = batters.computeIfAbsent(b.getBatter(), MutableBatter::new);
            bat.runs += b.getRunsBatter();
            if (b.getExtraType() != ExtraType.WIDE) {
                bat.ballsFaced++;
            }
            if (b.getRunsBatter() == 4) {
                bat.fours++;
                totalFours++;
            } else if (b.getRunsBatter() == 6) {
                bat.sixes++;
                totalSixes++;
            }
            if (b.isWicket()) {
                bat.dismissed = true;
                bat.dismissal = (b.getWicketType() == null ? "out" : b.getWicketType())
                        + " b " + b.getBowler();
            }

            MutableBowler bowl = bowlers.computeIfAbsent(b.getBowler(), MutableBowler::new);
            if (b.isLegal()) {
                bowl.legalBalls++;
            }
            if (b.getExtraType() != ExtraType.BYE && b.getExtraType() != ExtraType.LEG_BYE) {
                bowl.runsConceded += totalBallRuns;
            }
            if (b.isWicket()) {
                bowl.wickets++;
                wickets.add(new WicketRecord(
                        b.getInnings(),
                        (b.getOverNumber() - 1) + "." + b.getBallInOver(),
                        b.getDismissedPlayer() == null ? b.getBatter() : b.getDismissedPlayer(),
                        b.getBowler(),
                        b.getWicketType() == null ? "wicket" : b.getWicketType(),
                        b.getTotalRunsAfter() + "/" + b.getWicketsAfter()
                ));
            }

            switch (b.getExtraType()) {
                case WIDE -> wides += b.getRunsExtras();
                case NO_BALL -> noBalls += b.getRunsExtras();
                case BYE -> byes += b.getRunsExtras();
                case LEG_BYE -> legByes += b.getRunsExtras();
                case NONE -> { }
            }
        }

        List<BatterStat> batterStats = batters.values().stream()
                .map(m -> new BatterStat(
                        m.name,
                        m.runs,
                        m.ballsFaced,
                        m.fours,
                        m.sixes,
                        m.ballsFaced == 0 ? 0.0 : round2((m.runs * 100.0) / m.ballsFaced),
                        m.dismissed,
                        m.dismissal
                ))
                .sorted(Comparator.comparingInt(BatterStat::runs).reversed()
                        .thenComparingInt(BatterStat::ballsFaced))
                .toList();

        List<BowlerStat> bowlerStats = bowlers.values().stream()
                .map(m -> new BowlerStat(
                        m.name,
                        m.wickets,
                        m.runsConceded,
                        ScoreboardCalculator.formatOvers(m.legalBalls),
                        m.legalBalls == 0 ? 0.0 : ScoreboardCalculator.calculateRunRate(m.runsConceded, m.legalBalls)
                ))
                .sorted(Comparator.comparingInt(BowlerStat::wickets).reversed()
                        .thenComparingInt(BowlerStat::runsConceded))
                .toList();

        BatterStat topScorer = batterStats.isEmpty() || batterStats.get(0).runs() == 0
                ? null : batterStats.get(0);
        BowlerStat topWicketTaker = bowlerStats.isEmpty() || bowlerStats.get(0).wickets() == 0
                ? null : bowlerStats.get(0);

        List<InningsSummaryFact> inningsFacts = inningsMap.values().stream()
                .map(i -> new InningsSummaryFact(
                        i.innings,
                        i.battingTeam,
                        i.runs,
                        i.wickets,
                        ScoreboardCalculator.formatOvers(i.legalBalls),
                        ScoreboardCalculator.calculateRunRate(i.runs, i.legalBalls)
                ))
                .toList();

        int fromIndex = Math.max(0, cycleBalls.size() - 6);
        List<RecentBallFact> recentBalls = cycleBalls.subList(fromIndex, cycleBalls.size()).stream()
                .map(b -> new RecentBallFact(
                        b.getSeq(),
                        b.getInnings(),
                        (b.getOverNumber() - 1) + "." + b.getBallInOver(),
                        b.getBatter(),
                        b.getBowler(),
                        b.getRunsBatter() + b.getRunsExtras(),
                        b.getExtraType().name(),
                        b.isWicket(),
                        b.getWicketType()
                ))
                .toList();

        ExtrasFact extras = new ExtrasFact(wides, noBalls, byes, legByes, wides + noBalls + byes + legByes);

        return new MatchFacts(
                match.getId(),
                match.getTitle(),
                match.getTeamA(),
                match.getTeamB(),
                match.getBattingTeam(),
                match.getStatus(),
                match.getCurrentInnings(),
                match.getTotalRuns(),
                match.getWickets(),
                ScoreboardCalculator.formatOvers(match.getLegalBalls()),
                ScoreboardCalculator.calculateRunRate(match.getTotalRuns(), match.getLegalBalls()),
                match.getTargetRuns(),
                match.getMatchResult(),
                cycleBalls.size(),
                totalFours,
                totalSixes,
                extras,
                topScorer,
                topWicketTaker,
                batterStats,
                bowlerStats,
                wickets,
                inningsFacts,
                recentBalls
        );
    }

    private static double round2(double val) {
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static final class MutableBatter {
        private final String name;
        private int runs;
        private int ballsFaced;
        private int fours;
        private int sixes;
        private boolean dismissed;
        private String dismissal = "not out";

        private MutableBatter(String name) {
            this.name = name;
        }
    }

    private static final class MutableBowler {
        private final String name;
        private int wickets;
        private int runsConceded;
        private int legalBalls;

        private MutableBowler(String name) {
            this.name = name;
        }
    }

    private static final class MutableInnings {
        private final int innings;
        private final String battingTeam;
        private int runs;
        private int wickets;
        private int legalBalls;
        private int ballCount;

        private MutableInnings(int innings, String battingTeam) {
            this.innings = innings;
            this.battingTeam = battingTeam;
        }
    }

    public record BatterStat(
            String batter, int runs, int ballsFaced, int fours, int sixes, double strikeRate, boolean dismissed, String dismissal
    ) {
    }

    public record BowlerStat(
            String bowler, int wickets, int runsConceded, String overs, double economy
    ) {
    }

    public record ExtrasFact(int wides, int noBalls, int byes, int legByes, int total) {
    }

    public record WicketRecord(
            int innings, String overBall, String dismissed, String bowler, String wicketType, String scoreAtFall
    ) {
    }

    public record InningsSummaryFact(
            int innings, String battingTeam, int runs, int wickets, String overs, double runRate
    ) {
    }

    public record RecentBallFact(
            int seq, int innings, String overBall, String batter, String bowler, int runs, String extraType, boolean wicket, String wicketType
    ) {
    }

    public record MatchFacts(
            String matchId,
            String title,
            String teamA,
            String teamB,
            String battingTeam,
            String status,
            int currentInnings,
            int runs,
            int wickets,
            String overs,
            double runRate,
            Integer targetRuns,
            String matchResult,
            int totalDeliveries,
            int totalFours,
            int totalSixes,
            ExtrasFact extras,
            BatterStat topScorer,
            BowlerStat topWicketTaker,
            List<BatterStat> battingCard,
            List<BowlerStat> bowlingCard,
            List<WicketRecord> fallOfWickets,
            List<InningsSummaryFact> inningsTotals,
            List<RecentBallFact> recentBalls
    ) {
    }
}
