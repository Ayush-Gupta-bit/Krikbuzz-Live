package com.krikbuzz.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.config.AppProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Lightweight LLM client using Spring RestClient supporting Gemini and OpenAI-compatible
 * providers (Groq, OpenRouter, OpenAI). Returns Optional.empty() cleanly when unconfigured
 * or when an upstream request fails/times out.
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final AppProperties.Llm config;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public LlmClient(AppProperties properties, ObjectMapper objectMapper) {
        this.config = properties.getLlm();
        this.objectMapper = objectMapper;
        Duration timeout = Duration.ofMillis(Math.max(1000, config.getTimeoutMs()));
        HttpClient jdkClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdkClient);
        factory.setReadTimeout(timeout);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public boolean isConfigured() {
        String provider = normalizedProvider();
        return !"none".equals(provider)
                && config.getApiKey() != null
                && !config.getApiKey().isBlank();
    }

    public Optional<String> generate(String systemPrompt, String userPrompt, boolean jsonMode) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            return switch (normalizedProvider()) {
                case "gemini" -> callGemini(systemPrompt, userPrompt, jsonMode);
                case "groq", "openrouter", "openai", "openai-compatible" ->
                        callOpenAiCompatible(systemPrompt, userPrompt, jsonMode);
                default -> {
                    log.warn("Unsupported LLM provider '{}'; skipping LLM call", config.getProvider());
                    yield Optional.empty();
                }
            };
        } catch (Exception ex) {
            log.warn("LLM request failed (provider={}): {}", config.getProvider(), ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> callGemini(String systemPrompt, String userPrompt, boolean jsonMode) {
        String baseUrl = hasText(config.getBaseUrl())
                ? trimTrailingSlash(config.getBaseUrl())
                : "https://generativelanguage.googleapis.com";
        String model = hasText(config.getModel()) ? config.getModel().trim() : "gemini-2.5-flash";
        String url = baseUrl + "/v1beta/models/" + model + ":generateContent?key=" + config.getApiKey().trim();

        Map<String, Object> generationConfig = jsonMode
                ? Map.of("temperature", 0.2, "responseMimeType", "application/json")
                : Map.of("temperature", 0.4);

        Map<String, Object> payload = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", generationConfig
        );

        String responseBody = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        if (!hasText(responseBody)) {
            return Optional.empty();
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String text = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(null);
            return hasText(text) ? Optional.of(text.trim()) : Optional.empty();
        } catch (Exception ex) {
            log.warn("Failed to parse Gemini response: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> callOpenAiCompatible(String systemPrompt, String userPrompt, boolean jsonMode) {
        String provider = normalizedProvider();
        String baseUrl = hasText(config.getBaseUrl())
                ? trimTrailingSlash(config.getBaseUrl())
                : switch (provider) {
                    case "groq" -> "https://api.groq.com/openai/v1";
                    case "openrouter" -> "https://openrouter.ai/api/v1";
                    default -> "https://api.openai.com/v1";
                };
        String model = hasText(config.getModel())
                ? config.getModel().trim()
                : switch (provider) {
                    case "groq" -> "llama-3.1-8b-instant";
                    case "openrouter" -> "google/gemini-2.0-flash-001";
                    default -> "gpt-4o-mini";
                };

        Map<String, Object> payload = jsonMode
                ? Map.of(
                        "model", model,
                        "temperature", 0.2,
                        "response_format", Map.of("type", "json_object"),
                        "messages", List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt)
                        )
                )
                : Map.of(
                        "model", model,
                        "temperature", 0.4,
                        "messages", List.of(
                                Map.of("role", "system", "content", systemPrompt),
                                Map.of("role", "user", "content", userPrompt)
                        )
                );

        String responseBody = restClient.post()
                .uri(baseUrl + "/chat/completions")
                .header("Authorization", "Bearer " + config.getApiKey().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        if (!hasText(responseBody)) {
            return Optional.empty();
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String text = root.path("choices").path(0).path("message").path("content").asText(null);
            return hasText(text) ? Optional.of(text.trim()) : Optional.empty();
        } catch (Exception ex) {
            log.warn("Failed to parse OpenAI-compatible response: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String normalizedProvider() {
        return config.getProvider() == null ? "none" : config.getProvider().trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String trimTrailingSlash(String url) {
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
