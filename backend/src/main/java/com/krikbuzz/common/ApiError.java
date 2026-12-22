package com.krikbuzz.common;

import java.time.Instant;
import java.util.Map;

public record ApiError(
        int status,
        String error,
        String message,
        Map<String, String> details,
        Instant timestamp
) {
    public static ApiError of(int status, String error, String message) {
        return new ApiError(status, error, message, Map.of(), Instant.now());
    }

    public static ApiError of(int status, String error, String message, Map<String, String> details) {
        return new ApiError(status, error, message, details, Instant.now());
    }
}
