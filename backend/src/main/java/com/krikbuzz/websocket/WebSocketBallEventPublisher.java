package com.krikbuzz.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallEventPublisher;
import com.krikbuzz.prediction.PredictionScoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Primary BallEventPublisher: serializes the ball DTO once and fans it out to
 * all local WebSocket sessions registered for that match.
 */
@Component
@Primary
public class WebSocketBallEventPublisher implements BallEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(WebSocketBallEventPublisher.class);

    private final WsSessionRegistry registry;
    private final ObjectMapper objectMapper;
    private final PredictionScoringService predictionScoringService;

    public WebSocketBallEventPublisher(
            WsSessionRegistry registry,
            ObjectMapper objectMapper,
            PredictionScoringService predictionScoringService
    ) {
        this.registry = registry;
        this.objectMapper = objectMapper;
        this.predictionScoringService = predictionScoringService;
    }

    @Override
    public void onBallCommitted(BallDto ball, boolean overCompleted, boolean inningsCompleted, boolean matchCompleted) {
        try {
            String json = objectMapper.writeValueAsString(ball);
            registry.broadcastBall(ball.matchId(), ball.seq(), json);
            log.debug("Broadcast ball match={} seq={} clients={}",
                    ball.matchId(), ball.seq(), registry.activeConnectionCount(ball.matchId()));
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize ball event match={} seq={}", ball.matchId(), ball.seq(), ex);
        }

        if (overCompleted || inningsCompleted) {
            try {
                predictionScoringService.scoreOverAndBroadcast(ball);
            } catch (Exception ex) {
                log.error("Failed to score predictions match={} over={}", ball.matchId(), ball.over(), ex);
            }
        }
    }
}
