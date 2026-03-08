package com.github.accessreport.exception;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

/**
 * Standard error response body returned for all non-2xx responses.
 */
@Value
@Builder
public class ErrorResponse {

    int status;
    String error;
    String message;
    String path;

    @Builder.Default
    Instant timestamp = Instant.now();
}
