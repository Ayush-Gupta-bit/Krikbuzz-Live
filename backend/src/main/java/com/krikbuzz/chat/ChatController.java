package com.krikbuzz.chat;

import com.krikbuzz.auth.AuthPrincipal;
import com.krikbuzz.chat.ChatDtos.ChatHistoryResponse;
import com.krikbuzz.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.chat.ChatDtos.PostChatRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatMessageDto> postMessage(
            @PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody PostChatRequest request
    ) {
        ChatMessageDto created = chatService.postMessage(id, principal, request.text());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ChatHistoryResponse getHistory(
            @PathVariable String id,
            @RequestParam(name = "limit", defaultValue = "50") int limit
    ) {
        return new ChatHistoryResponse(chatService.getRecentMessages(id, limit));
    }
}
