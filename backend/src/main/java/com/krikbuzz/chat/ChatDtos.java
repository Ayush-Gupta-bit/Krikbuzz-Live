package com.krikbuzz.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record PostChatRequest(
            @NotBlank(message = "Message text cannot be blank")
            @Size(max = 500, message = "Message text must be at most 500 characters")
            String text
    ) {
    }

    public record ChatMessageDto(
            String type,
            String id,
            String matchId,
            String userId,
            String userName,
            String text,
            Instant createdAt
    ) {
        public static ChatMessageDto from(ChatMessageEntity e) {
            return new ChatMessageDto(
                    "chat",
                    e.getId(),
                    e.getMatchId(),
                    e.getUserId(),
                    e.getUserName(),
                    e.getText(),
                    e.getCreatedAt()
            );
        }
    }

    public record ChatHistoryResponse(List<ChatMessageDto> messages) {
    }
}
