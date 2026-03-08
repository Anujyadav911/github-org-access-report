package com.github.accessreport.model.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

/**
 * Top-level response body for the access report endpoint.
 *
 * <p>JSON serialization uses snake_case (configured globally via
 * {@code spring.jackson.property-naming-strategy=SNAKE_CASE}).</p>
 *
 * <p>Example:</p>
 * <pre>{@code
 * {
 *   "organization": "my-org",
 *   "generated_at": "2024-01-15T10:30:00Z",
 *   "total_repositories": 42,
 *   "total_users": 128,
 *   "users": [ ... ]
 * }
 * }</pre>
 */
@Value
@Builder
public class AccessReportResponse {

    /** Name of the GitHub organization. */
    String organization;

    /** UTC timestamp when this report was generated. */
    Instant generatedAt;

    /** Total number of repositories found in the organization. */
    int totalRepositories;

    /** Total number of distinct users with access to at least one repository. */
    int totalUsers;

    /** Per-user access details, sorted alphabetically by username. */
    List<UserAccessReportDto> users;
}
