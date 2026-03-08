package com.github.accessreport.controller;

import com.github.accessreport.model.dto.AccessReportResponse;
import com.github.accessreport.model.dto.ApiResponse;
import com.github.accessreport.service.AccessReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing the GitHub organization access report API.
 *
 * <p>Base path: {@code /api/v1/organizations}</p>
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method</th><th>Path</th><th>Description</th></tr>
 *   <tr>
 *     <td>GET</td>
 *     <td>{@code /{orgName}/access-report}</td>
 *     <td>Returns the access report (cached for 5 min)</td>
 *   </tr>
 *   <tr>
 *     <td>POST</td>
 *     <td>{@code /{orgName}/access-report/refresh}</td>
 *     <td>Evicts the cache and returns a freshly generated report</td>
 *   </tr>
 * </table>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
@Tag(name = "Access Report", description = "GitHub Organization Repository Access Report")
public class AccessReportController {

    private final AccessReportService accessReportService;

    // ─── GET: access report ────────────────────────────────────────────────────

    @GetMapping("/{orgName}/access-report")
    @Operation(
            summary = "Get organization access report",
            description = """
                    Returns a JSON report mapping every GitHub user to the repositories
                    they can access within the specified organization, along with their
                    permission level for each repository.

                    Results are cached for **5 minutes**. Use the `POST .../refresh`
                    endpoint to force a cache invalidation.
                    """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "Report generated successfully",
                    content = @Content(schema = @Schema(implementation = AccessReportResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "Organization not found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "GitHub rate limit exceeded"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "Error communicating with GitHub API")
    })
    public ResponseEntity<ApiResponse<AccessReportResponse>> getAccessReport(
            @PathVariable
            @NotBlank(message = "Organization name must not be blank")
            @Parameter(description = "GitHub organization login name", example = "octocat")
            String orgName) {

        log.info("GET access-report for org='{}'", orgName);
        AccessReportResponse report = accessReportService.generateReport(orgName);
        return ResponseEntity.ok(ApiResponse.success(report));
    }

    // ─── POST: force refresh ───────────────────────────────────────────────────

    @PostMapping("/{orgName}/access-report/refresh")
    @Operation(
            summary = "Refresh organization access report",
            description = """
                    Invalidates the cached report for the specified organization and
                    fetches fresh data from GitHub.  Use this when you know the access
                    configuration has changed and do not want to wait for the 5-minute
                    TTL to expire.
                    """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
                    description = "Report refreshed successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                    description = "Organization not found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429",
                    description = "GitHub rate limit exceeded"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502",
                    description = "Error communicating with GitHub API")
    })
    public ResponseEntity<ApiResponse<AccessReportResponse>> refreshAccessReport(
            @PathVariable
            @NotBlank(message = "Organization name must not be blank")
            @Parameter(description = "GitHub organization login name", example = "octocat")
            String orgName) {

        log.info("POST access-report/refresh for org='{}'", orgName);
        // Evict first (goes through the Spring AOP proxy → cache eviction)
        accessReportService.evictReport(orgName);
        // Then re-generate (cache miss → fresh fetch → result stored in cache)
        AccessReportResponse report = accessReportService.generateReport(orgName);
        return ResponseEntity.ok(ApiResponse.success(report));
    }
}
