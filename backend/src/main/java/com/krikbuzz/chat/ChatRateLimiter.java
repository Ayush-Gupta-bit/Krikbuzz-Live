package com.krikbuzz.chat;

import com.krikbuzz.config.AppProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Sliding-window per-user rate limiter (default: 5 messages per 10 seconds).
 * Enforced BEFORE AI moderation so spammers cannot burn LLM quota.
 */
@Component
public class ChatRateLimiter {

    private final int maxMessages;
    private final Duration window;
    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public ChatRateLimiter(AppProperties properties) {
        this.maxMessages = Math.max(1, properties.getChat().getRateLimitMax());
        this.window = Duration.ofSeconds(Math.max(1, properties.getChat().getRateLimitWindowSeconds()));
    }

    public boolean tryAcquire(String userId) {
        return tryAcquire(userId, Instant.now());
    }

    boolean tryAcquire(String userId, Instant now) {
        Deque<Instant> timestamps = buckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        Instant cutoff = now.minus(window);
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxMessages) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    public int getWindowSeconds() {
        return (int) window.toSeconds();
    }

    public int getMaxMessages() {
        return maxMessages;
    }
}
