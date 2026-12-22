package com.krikbuzz.simulator;

import com.krikbuzz.config.AppProperties;
import com.krikbuzz.match.MatchEntity;
import com.krikbuzz.match.MatchRepository;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drives the always-live demo match at least once every 3 seconds (default: 2500ms).
 * Looping continues forever across cycles while keeping seq strictly increasing.
 */
@Component
@ConditionalOnProperty(prefix = "app.simulator", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DemoBallSimulator {

    private static final Logger log = LoggerFactory.getLogger(DemoBallSimulator.class);

    private final BallSimulationService simulationService;
    private final MatchRepository matchRepository;
    private final AppProperties properties;
    private final AtomicInteger breakTicksRemaining = new AtomicInteger(0);

    public DemoBallSimulator(
            BallSimulationService simulationService,
            MatchRepository matchRepository,
            AppProperties properties
    ) {
        this.simulationService = simulationService;
        this.matchRepository = matchRepository;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:2500}", initialDelay = 2000)
    public void tick() {
        String matchId = properties.getSimulator().getMatchId();
        try {
            MatchEntity match = matchRepository.findById(matchId).orElse(null);
            if (match == null) {
                return;
            }
            if ("INNINGS_BREAK".equals(match.getStatus()) || "COMPLETED".equals(match.getStatus())) {
                int remaining = breakTicksRemaining.get();
                if (remaining > 0) {
                    breakTicksRemaining.decrementAndGet();
                    return;
                }
                simulationService.transitionBreakOrResetIfNeeded(matchId);
                return;
            }

            var response = simulationService.simulateBalls(matchId, 1, null);
            String newStatus = response.match().status();
            if ("INNINGS_BREAK".equals(newStatus) || "COMPLETED".equals(newStatus)) {
                breakTicksRemaining.set(Math.max(0, properties.getSimulator().getBreakTicks()));
            }
        } catch (Exception ex) {
            log.warn("Demo simulator tick failed for match {}: {}", matchId, ex.getMessage());
        }
    }
}
