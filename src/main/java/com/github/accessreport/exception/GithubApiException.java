package com.github.accessreport.exception;

/**
 * Thrown when a generic error occurs while communicating with the GitHub API
 * (e.g. authentication failure, server error, or network issue).
 */
public class GithubApiException extends RuntimeException {

    public GithubApiException(String message) {
        super(message);
    }

    public GithubApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
