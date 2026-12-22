package com.krikbuzz.prediction;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallEntity;
import com.krikbuzz.match.BallRepository;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardResponse;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardWsEvent;
import com.krikbuzz.websocket.WsSessionRegistry;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionScoringService {

    private static final Logger log = LoggerFactory.getLogger(PredictionScoringService.class);

    private final PredictionRepository predictionRepository;
    private final BallRepository ballRepository;
    private final PredictionService predictionService;
    private final WsSessionRegistry wsSessionRegistry;
    private final ObjectMapper objectMapper;

    public PredictionScoringService(
            PredictionRepository predictionRepository,
            BallRepository ballRepository,
            PredictionService predictionService,
            WsSessionRegistry wsSessionRegistry,
            ObjectMapper objectMapper
    ) {
        this.predictionRepository = predictionRepository;
        this.ballRepository = ballRepository;
        this.predictionService = predictionService;
        this.wsSessionRegistry = wsSessionRegistry;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public int scoreOverAndBroadcast(BallDto lastBall) {
        String matchId = lastBall.matchId();
        int cycle = lastBall.cycle();
        int innings = lastBall.innings();
        int over = lastBall.over();

        List<PredictionEntity> pending = predictionRepository
                .findByMatchIdAndCycleAndInningsAndOverNumberAndStatus(matchId, cycle, innings, over, "PENDING");
        if (pending.isEmpty()) {
            return 0;
        }

        List<BallEntity> overBalls = ballRepository
                .findByMatchIdAndCycleAndInningsAndOverNumberOrderBySeqAsc(matchId, cycle, innings, over);
        int actualRuns = overBalls.stream()
                .mapToInt(b -> b.getRunsBatter() + b.getRunsExtras())
                .sum();
        PredictionBucket actualBucket = PredictionBucket.forRuns(actualRuns);
        Instant now = Instant.now();

        for (PredictionEntity prediction : pending) {
            PredictionBucket predicted = PredictionBucket.fromWireValue(prediction.getBucket());
            int points = PredictionBucket.score(predicted, actualBucket);
            prediction.markScored(actualRuns, actualBucket.getWireValue(), points, now);
        }
        predictionRepository.saveAllAndFlush(pending);

        LeaderboardResponse leaderboard = predictionService.buildLeaderboard(matchId, cycle);
        broadcastLeaderboard(leaderboard);
        log.info("Scored {} predictions for match={} cycle={} inn={} over={} actualRuns={} bucket={}",
                pending.size(), matchId, cycle, innings, over, actualRuns, actualBucket.getWireValue());
        return pending.size();
    }

    private void broadcastLeaderboard(LeaderboardResponse leaderboard) {
        try {
            String json = objectMapper.writeValueAsString(LeaderboardWsEvent.of(leaderboard));
            wsSessionRegistry.broadcastEvent(leaderboard.matchId(), json);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize leaderboard WS event for match {}", leaderboard.matchId(), ex);
        }
    }
}
