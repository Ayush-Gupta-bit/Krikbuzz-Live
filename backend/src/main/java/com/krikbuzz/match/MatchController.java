package com.krikbuzz.match;

import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.BallDtos.BallDto;
import com.krikbuzz.match.BallDtos.BallsResponse;
import com.krikbuzz.match.BallDtos.SimulateRequest;
import com.krikbuzz.match.BallDtos.SimulateResponse;
import com.krikbuzz.simulator.BallSimulationService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final BallSimulationService simulationService;

    public MatchController(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            BallSimulationService simulationService
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.simulationService = simulationService;
    }

    @GetMapping
    public Map<String, List<MatchSummaryDto>> listMatches() {
        List<MatchSummaryDto> matches = matchRepository.findAll()
                .stream()
                .map(MatchSummaryDto::from)
                .toList();
        return Map.of("matches", matches);
    }

    @GetMapping("/{id}")
    public MatchSummaryDto getMatch(@PathVariable String id) {
        MatchEntity match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id));
        return MatchSummaryDto.from(match);
    }

    @GetMapping("/{id}/balls")
    public BallsResponse getBallsSince(
            @PathVariable String id,
            @RequestParam(name = "since", defaultValue = "0") int since
    ) {
        if (since < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Query parameter 'since' must be >= 0");
        }
        MatchEntity match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id));

        List<BallDto> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, since)
                .stream()
                .map(b -> {
                    String battingTeam = b.getInnings() == 1 ? match.getTeamA() : match.getTeamB();
                    Integer target = b.getInnings() == 2 ? match.getTargetRuns() : null;
                    return BallDto.from(b, battingTeam, target, match.getStatus());
                })
                .toList();
        return new BallsResponse(balls);
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public SimulateResponse simulate(
            @PathVariable String id,
            @Valid @RequestBody(required = false) SimulateRequest request
    ) {
        int count = request == null ? 1 : request.resolvedCount();
        String outcome = request == null ? null : request.outcome();
        return simulationService.simulateBalls(id, count, outcome);
    }
}
