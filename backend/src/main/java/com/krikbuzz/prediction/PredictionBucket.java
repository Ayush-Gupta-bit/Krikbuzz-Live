package com.krikbuzz.prediction;

import com.fasterxml.jackson.annotation.JsonValue;
import com.krikbuzz.common.ApiException;
import org.springframework.http.HttpStatus;

public enum PredictionBucket {
    LOW("0-5", 0),
    MEDIUM("6-10", 1),
    HIGH("11+", 2);

    private final String wireValue;
    private final int index;

    PredictionBucket(String wireValue, int index) {
        this.wireValue = wireValue;
        this.index = index;
    }

    @JsonValue
    public String getWireValue() {
        return wireValue;
    }

    public int getIndex() {
        return index;
    }

    public static PredictionBucket fromWireValue(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "bucket is required (0-5, 6-10, or 11+)");
        }
        String trimmed = raw.trim();
        for (PredictionBucket b : values()) {
            if (b.wireValue.equals(trimmed)) {
                return b;
            }
        }
        throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "Invalid bucket '" + raw + "'. Allowed values: 0-5, 6-10, 11+"
        );
    }

    public static PredictionBucket forRuns(int totalOverRuns) {
        if (totalOverRuns <= 5) {
            return LOW;
        }
        if (totalOverRuns <= 10) {
            return MEDIUM;
        }
        return HIGH;
    }

    /**
     * Exact match = 10 points, adjacent bucket = 3 points, opposite (0-5 vs 11+) = 0 points.
     */
    public static int score(PredictionBucket predicted, PredictionBucket actual) {
        int diff = Math.abs(predicted.index - actual.index);
        if (diff == 0) {
            return 10;
        }
        if (diff == 1) {
            return 3;
        }
        return 0;
    }
}
