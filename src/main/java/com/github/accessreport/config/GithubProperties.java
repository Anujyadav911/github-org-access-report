package com.github.accessreport.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Strongly-typed configuration properties bound from the {@code github.*}
 * namespace in {@code application.yml}.
 *
 * <p>Bean validation is applied on startup – the application will refuse to
 * start if {@code GITHUB_TOKEN} is absent or blank.</p>
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "github")
public class GithubProperties {

    /**
     * Personal Access Token (PAT) used to authenticate with the GitHub API.
     * Required scopes: {@code repo}, {@code read:org}.
     * Set via the {@code GITHUB_TOKEN} environment variable.
     */
    @NotBlank(message = "github.token must be set. Export GITHUB_TOKEN=<your-pat> before starting.")
    private String token;

    private Api api = new Api();

    @Data
    public static class Api {

        /** GitHub REST API base URL. */
        private String baseUrl = "https://api.github.com";

        /** HTTP read/connect timeout (seconds) per individual request. */
        @Min(1)
        private int timeoutSeconds = 30;

        /**
         * Maximum number of concurrent threads used when fetching repository
         * collaborators in parallel. Tune to stay within GitHub rate limits.
         */
        @Min(1)
        private int maxConcurrentRequests = 20;

        /** Items per page. GitHub's maximum is 100. */
        @Min(1)
        private int perPage = 100;
    }
}
