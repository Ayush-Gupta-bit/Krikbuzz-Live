package com.krikbuzz.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.ai.LlmClient;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Two-stage moderation guard for fan chat (M5):
 * 1) Fast deterministic safety filter for clear abuse/threats/slurs (works offline & in tests).
 * 2) LLM moderation classifier when an LLM API key is configured.
 */
@Service
public class ModerationService {

    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);

    private static final String MODERATION_SYSTEM_PROMPT = """
            You are a strict content moderator for a live cricket fan chat.
            Classify whether the fan message is safe to display.
            Block hate speech, slurs, harassment, severe profanity, threats of violence, doxxing, or spam scams.
            Friendly cricket banter (e.g. "what a terrible shot!", "India will crush them!") IS allowed.
            Respond with ONLY JSON: {"allowed": true|false, "reason": "short reason"}
            """;

    private static final List<Pattern> BLOCKED_PATTERNS = List.of(
            Pattern.compile("\\b(kill\\s+yourself|kys|go\\s+die)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(i\\s+will\\s+kill|murder\\s+you|bomb\\s+the\\s+stadium)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(idiot|moron|stupid\\s+bitch|bastard|asshole|motherfucker|fucker|fuck\\s+you|shithead|slut|whore|cunt|retard)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(nigger|faggot|chinki|paki)\\b", Pattern.CASE_INSENSITIVE)
    );

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public ModerationService(LlmClient llmClient, ObjectMapper objectMapper) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    public ModerationResult checkMessage(String text) {
        // Stage 1: Deterministic local filter (zero latency, guarantees abuse blocking without LLM key)
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[\\s]+", " ");
        for (Pattern pattern : BLOCKED_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return ModerationResult.block("Abusive or harassing language detected");
            }
        }

        // Stage 2: AI moderation via configured LLM provider
        Optional<String> llmRaw = llmClient.generate(MODERATION_SYSTEM_PROMPT, "Message: " + text, true);
        if (llmRaw.isEmpty()) {
            return ModerationResult.allow();
        }

        try {
            JsonNode json = objectMapper.readTree(stripCodeFences(llmRaw.get()));
            boolean allowed = json.path("allowed").asBoolean(true);
            String reason = json.path("reason").asText("Message violates community guidelines");
            return allowed ? ModerationResult.allow() : ModerationResult.block(reason);
        } catch (Exception ex) {
            log.warn("Failed to parse LLM moderation output; failing open: {}", ex.getMessage());
            return ModerationResult.allow();
        }
    }

    private static String stripCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return trimmed;
    }

    public record ModerationResult(boolean allowed, String reason) {
        public static ModerationResult allow() {
            return new ModerationResult(true, null);
        }

        public static ModerationResult block(String reason) {
            return new ModerationResult(false, reason);
        }
    }
}
