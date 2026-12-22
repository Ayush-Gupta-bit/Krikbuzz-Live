package com.krikbuzz.ai;

import com.krikbuzz.ai.AiDtos.AskRequest;
import com.krikbuzz.ai.AiDtos.AskResponse;
import com.krikbuzz.ai.AiDtos.SummariesResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches/{id}")
public class AiController {

    private final AskMatchService askMatchService;
    private final InningsSummaryService inningsSummaryService;

    public AiController(AskMatchService askMatchService, InningsSummaryService inningsSummaryService) {
        this.askMatchService = askMatchService;
        this.inningsSummaryService = inningsSummaryService;
    }

    @PostMapping("/ask")
    public AskResponse askMatch(
            @PathVariable String id,
            @Valid @RequestBody AskRequest request
    ) {
        return askMatchService.ask(id, request.question());
    }

    @GetMapping("/summaries")
    public SummariesResponse getSummaries(@PathVariable String id) {
        return new SummariesResponse(inningsSummaryService.getSummaries(id));
    }
}
