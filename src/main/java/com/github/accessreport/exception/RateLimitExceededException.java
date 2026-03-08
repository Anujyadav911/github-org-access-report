package com.github.accessreport.exception;

/**
 * Thrown when the GitHub API signals that the authenticated user's rate limit
 * has been exhausted (HTTP 403 with a rate-limit body, or HTTP 429).
 */
public class RateLimitExceededException extends RuntimeException {

    public RateLimitExceededException(String message) {
        super(message);
    }
}
