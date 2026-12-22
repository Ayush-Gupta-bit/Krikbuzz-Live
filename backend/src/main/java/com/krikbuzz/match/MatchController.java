package com.krikbuzz.match;

import com.krikbuzz.common.ApiException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;

    public MatchController(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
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

    /**
     * Phase 1 guard verification endpoint:
     * unauthenticated -> 401, fan -> 403, admin -> 501 until Phase 2 implements ball simulation.
     */
    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> simulate(@PathVariable String id) {
        if (!matchRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id);
        }
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body(Map.of(
                        "status", "not_implemented",
                        "message", "Ball simulation engine will be implemented in Phase 2",
                        "matchId", id
                ));
    }
}
