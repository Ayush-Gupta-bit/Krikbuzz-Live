package com.krikbuzz.prediction;

import com.krikbuzz.auth.AuthPrincipal;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.prediction.PredictionDtos.CreatePredictionRequest;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardEntry;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardResponse;
import com.krikbuzz.prediction.PredictionDtos.PredictionDto;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionService {

    private final PredictionRepository predictionRepository;
    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;

    public PredictionService(
            PredictionRepository predictionRepository,
            MatchRepository matchRepository,
            BallRepository ballRepository
    ) {
        this.predictionRepository = predictionRepository;
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional
    public PredictionDto createPrediction(String matchId, AuthPrincipal principal, CreatePredictionRequest request) {
        PredictionBucket bucket = PredictionBucket.fromWireValue(request.bucket());
        int innings = request.innings();
        int over = request.over();

        if (innings != 1 && innings != 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "innings must be 1 or 2");
        }

        // Row-lock match so an over cannot start concurrently with a prediction insert.
        MatchEntity match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        if (over < 1 || over > match.getTotalOvers()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "over must be between 1 and " + match.getTotalOvers()
            );
        }

        if ("COMPLETED".equals(match.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Match is completed; predictions are closed");
        }
        if (innings < match.getCurrentInnings()) {
            throw new ApiException(HttpStatus.CONFLICT, "Innings " + innings + " has already finished");
        }
        if (innings == match.getCurrentInnings() && "INNINGS_BREAK".equals(match.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Innings " + innings + " has already finished");
        }
        if (innings > match.getCurrentInnings()
                && !(innings == match.getCurrentInnings() + 1 && "INNINGS_BREAK".equals(match.getStatus()))) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Predictions for innings " + innings + " are not open yet"
            );
        }

        int cycle = match.getCycle();
        boolean overStarted = ballRepository.existsByMatchIdAndCycleAndInningsAndOverNumber(
                matchId, cycle, innings, over
        );
        if (overStarted) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Over " + over + " (innings " + innings + ") has already started; predictions are locked"
            );
        }

        boolean alreadyPredicted = predictionRepository.existsByMatchIdAndCycleAndUserIdAndInningsAndOverNumber(
                matchId, cycle, principal.userId(), innings, over
        );
        if (alreadyPredicted) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "You have already predicted over " + over + " (innings " + innings + ")"
            );
        }

        PredictionEntity entity = new PredictionEntity(
                UUID.randomUUID().toString(),
                matchId,
                cycle,
                principal.userId(),
                principal.name(),
                innings,
                over,
                bucket.getWireValue(),
                Instant.now()
        );
        try {
            predictionRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "You have already predicted over " + over + " (innings " + innings + ")"
            );
        }
        return PredictionDto.from(entity);
    }

    @Transactional(readOnly = true)
    public List<PredictionDto> getMyPredictions(String matchId, String userId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        return predictionRepository
                .findByMatchIdAndCycleAndUserIdOrderByInningsAscOverNumberAsc(matchId, match.getCycle(), userId)
                .stream()
                .map(PredictionDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getLeaderboard(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        return buildLeaderboard(matchId, match.getCycle());
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse buildLeaderboard(String matchId, int cycle) {
        List<PredictionEntity> all = predictionRepository.findByMatchIdAndCycle(matchId, cycle);
        Map<String, MutableStats> byUser = new LinkedHashMap<>();
        for (PredictionEntity p : all) {
            MutableStats stats = byUser.computeIfAbsent(
                    p.getUserId(),
                    id -> new MutableStats(id, p.getUserName())
            );
            stats.totalPredicted++;
            if ("SCORED".equals(p.getStatus())) {
                stats.scoredCount++;
                int pts = p.getPointsAwarded() == null ? 0 : p.getPointsAwarded();
                stats.points += pts;
                if (pts == 10) {
                    stats.exactHits++;
                } else if (pts == 3) {
                    stats.adjacentHits++;
                }
            }
        }

        List<MutableStats> sorted = new ArrayList<>(byUser.values());
        sorted.sort(Comparator
                .comparingInt((MutableStats s) -> s.points).reversed()
                .thenComparingInt((MutableStats s) -> s.exactHits).reversed()
                .thenComparingInt((MutableStats s) -> s.adjacentHits).reversed()
                .thenComparing(s -> s.name, String.CASE_INSENSITIVE_ORDER));

        List<LeaderboardEntry> entries = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            MutableStats s = sorted.get(i);
            entries.add(new LeaderboardEntry(
                    i + 1, s.userId, s.name, s.points, s.exactHits, s.adjacentHits, s.scoredCount, s.totalPredicted
            ));
        }
        return new LeaderboardResponse(matchId, cycle, entries);
    }

    private static final class MutableStats {
        private final String userId;
        private final String name;
        private int points;
        private int exactHits;
        private int adjacentHits;
        private int scoredCount;
        private int totalPredicted;

        private MutableStats(String userId, String name) {
            this.userId = userId;
            this.name = name;
        }
    }
}
