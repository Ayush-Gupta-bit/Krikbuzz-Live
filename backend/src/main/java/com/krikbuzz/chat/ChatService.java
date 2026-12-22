package com.krikbuzz.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.auth.AuthPrincipal;
import com.krikbuzz.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.chat.ModerationService.ModerationResult;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.match.MatchRepository;
import com.krikbuzz.websocket.WsSessionRegistry;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatMessageRepository chatRepository;
    private final MatchRepository matchRepository;
    private final ChatRateLimiter rateLimiter;
    private final ModerationService moderationService;
    private final WsSessionRegistry wsSessionRegistry;
    private final ObjectMapper objectMapper;

    public ChatService(
            ChatMessageRepository chatRepository,
            MatchRepository matchRepository,
            ChatRateLimiter rateLimiter,
            ModerationService moderationService,
            WsSessionRegistry wsSessionRegistry,
            ObjectMapper objectMapper
    ) {
        this.chatRepository = chatRepository;
        this.matchRepository = matchRepository;
        this.rateLimiter = rateLimiter;
        this.moderationService = moderationService;
        this.wsSessionRegistry = wsSessionRegistry;
        this.objectMapper = objectMapper;
    }

    public ChatMessageDto postMessage(String matchId, AuthPrincipal principal, String rawText) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }

        // Enforce rate limit BEFORE moderation so spammers cannot burn LLM quota.
        if (!rateLimiter.tryAcquire(principal.userId())) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded: max " + rateLimiter.getMaxMessages()
                            + " messages per " + rateLimiter.getWindowSeconds() + " seconds"
            );
        }

        String text = rawText.trim();
        ModerationResult moderation = moderationService.checkMessage(text);
        if (!moderation.allowed()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Message blocked by moderation: " + moderation.reason()
            );
        }

        ChatMessageEntity saved = persistMessage(matchId, principal, text);
        ChatMessageDto dto = ChatMessageDto.from(saved);
        broadcastChat(dto);
        return dto;
    }

    @Transactional
    protected ChatMessageEntity persistMessage(String matchId, AuthPrincipal principal, String text) {
        ChatMessageEntity entity = new ChatMessageEntity(
                UUID.randomUUID().toString(),
                matchId,
                principal.userId(),
                principal.name(),
                text,
                Instant.now()
        );
        return chatRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getRecentMessages(String matchId, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }
        int bounded = Math.max(1, Math.min(limit, 100));
        List<ChatMessageEntity> desc = chatRepository.findByMatchIdOrderByCreatedAtDesc(
                matchId, PageRequest.of(0, bounded)
        );
        List<ChatMessageDto> result = new ArrayList<>(desc.size());
        for (ChatMessageEntity e : desc) {
            result.add(ChatMessageDto.from(e));
        }
        Collections.reverse(result);
        return result;
    }

    private void broadcastChat(ChatMessageDto dto) {
        try {
            String json = objectMapper.writeValueAsString(dto);
            wsSessionRegistry.broadcastEvent(dto.matchId(), json);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize chat WS event match={} id={}", dto.matchId(), dto.id(), ex);
        }
    }
}
