package com.krikbuzz.prediction;

import com.krikbuzz.auth.AuthPrincipal;
import com.krikbuzz.prediction.PredictionDtos.CreatePredictionRequest;
import com.krikbuzz.prediction.PredictionDtos.LeaderboardResponse;
import com.krikbuzz.prediction.PredictionDtos.PredictionDto;
import com.krikbuzz.prediction.PredictionDtos.PredictionsListResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/predictions")
    public ResponseEntity<PredictionDto> createPrediction(
            @PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody CreatePredictionRequest request
    ) {
        PredictionDto created = predictionService.createPrediction(id, principal, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/predictions/me")
    public PredictionsListResponse myPredictions(
            @PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return new PredictionsListResponse(predictionService.getMyPredictions(id, principal.userId()));
    }

    @GetMapping("/leaderboard")
    public LeaderboardResponse leaderboard(@PathVariable String id) {
        return predictionService.getLeaderboard(id);
    }
}
