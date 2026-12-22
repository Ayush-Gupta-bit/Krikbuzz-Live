package com.krikbuzz.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AiDtos {

    private AiDtos() {
    }

    public record AskRequest(
            @NotBlank(message = "question is required")
            @Size(max = 400, message = "question must be at most 400 characters")
            String question
    ) {
    }

    public record AskResponse(
            String answer,
            boolean grounded
    ) {
    }

    public record CommentaryWsEvent(
            String type,
            String matchId,
            int seq,
            String commentary
    ) {
        public static CommentaryWsEvent of(String matchId, int seq, String commentary) {
            return new CommentaryWsEvent("commentary", matchId, seq, commentary);
        }
    }

    public record InningsSummaryDto(
            String type,
            String matchId,
            int cycle,
            int innings,
            List<String> highlights,
            Instant createdAt
    ) {
    }

    public record SummariesResponse(List<InningsSummaryDto> summaries) {
    }
}
