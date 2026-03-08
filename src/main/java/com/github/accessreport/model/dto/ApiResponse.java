package com.github.accessreport.model.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

/**
 * Generic API response envelope used for all endpoints.
 *
 * <p>Wraps the actual payload with metadata fields so clients can always
 * rely on a consistent response structure regardless of the endpoint.</p>
 *
 * @param <T> the type of the response payload
 */
@Value
@Builder
public class ApiResponse<T> {

    boolean success;

    T data;

    String message;

    @Builder.Default
    Instant timestamp = Instant.now();

    // ─── Static factory helpers ───────────────────────────────────────────────

    /**
     * Creates a successful response wrapping the given data payload.
     *
     * @param data the response payload
     * @param <T>  payload type
     * @return a successful {@link ApiResponse}
     */
    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .data(data)
                .build();
    }

    /**
     * Creates an error response with no payload.
     *
     * @param message human-readable error description
     * @param <T>     payload type (effectively {@code Void})
     * @return an error {@link ApiResponse}
     */
    public static <T> ApiResponse<T> error(String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .build();
    }
}
