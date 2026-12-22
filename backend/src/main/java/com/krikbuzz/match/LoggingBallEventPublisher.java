package com.krikbuzz.match;

import com.krikbuzz.match.BallDtos.BallDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingBallEventPublisher implements BallEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingBallEventPublisher.class);

    @Override
    public void onBallCommitted(BallDto ball, boolean overCompleted, boolean inningsCompleted, boolean matchCompleted) {
        log.debug(
                "Ball committed match={} seq={} over={}.{} runs={} wicket={} score={}/{} ({}) rr={} overEnd={} innEnd={} matchEnd={}",
                ball.matchId(),
                ball.seq(),
                ball.over() - 1,
                ball.ballInOver(),
                ball.runs(),
                ball.isWicket(),
                ball.scoreboard().runs(),
                ball.scoreboard().wickets(),
                ball.scoreboard().overs(),
                ball.scoreboard().runRate(),
                overCompleted,
                inningsCompleted,
                matchCompleted
        );
    }
}
