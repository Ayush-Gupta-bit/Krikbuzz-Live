package com.krikbuzz.match;

import com.krikbuzz.match.BallDtos.BallDto;

/**
 * Decouples ball simulation from realtime fan-out (Phase 3 WebSocket + Redis Pub/Sub)
 * and post-ball hooks (Phase 4 prediction scoring, Phase 6 async AI commentary).
 */
public interface BallEventPublisher {

    void onBallCommitted(BallDto ball, boolean overCompleted, boolean inningsCompleted, boolean matchCompleted);
}
