package com.github.accessreport.service;

import com.github.accessreport.config.CacheConfig;
import com.github.accessreport.model.dto.AccessReportResponse;
import com.github.accessreport.model.dto.RepositoryAccessDto;
import com.github.accessreport.model.dto.UserAccessReportDto;
import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Core business-logic service that orchestrates the access report generation.
 *
 * <h3>Report generation flow</h3>
 * <ol>
 *   <li>Fetch all repositories for the organization (paginated)</li>
 *   <li>Fetch all collaborators for every repository in parallel</li>
 *   <li>Invert the map: for each (repo, collaborator) pair, record that the
 *       user can access that repository with the given permission level</li>
 *   <li>Sort users alphabetically and repositories alphabetically within each user</li>
 * </ol>
 *
 * <h3>Caching</h3>
 * Results are cached per organization using Caffeine (TTL: 5 minutes).
 * Use the {@code POST /api/v1/organizations/{orgName}/access-report/refresh}
 * endpoint to force a cache eviction and re-fetch.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccessReportService {

    private final GithubApiService githubApiService;

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Generates (or returns a cached copy of) the access report for the given
     * GitHub organization.
     *
     * @param org the GitHub organization login name
     * @return the fully aggregated access report
     */
    @Cacheable(value = CacheConfig.ACCESS_REPORTS_CACHE, key = "#org")
    public AccessReportResponse generateReport(String org) {
        log.info("Generating access report for organization '{}'", org);
        long startMs = System.currentTimeMillis();

        // ── Step 1: Repositories ─────────────────────────────────────────────
        List<GithubRepository> repositories = githubApiService.getOrganizationRepositories(org);
        log.info("Found {} repositories in '{}'", repositories.size(), org);

        // ── Step 2: Collaborators (parallel) ─────────────────────────────────
        Map<GithubRepository, List<GithubCollaborator>> repoCollaborators =
                githubApiService.fetchAllRepoCollaborators(org, repositories);

        // ── Step 3: Aggregation – build user → [repo access] map ─────────────
        Map<String, List<RepositoryAccessDto>> userRepoMap = buildUserRepoMap(repoCollaborators);

        // ── Step 4: Build sorted user access report list ─────────────────────
        List<UserAccessReportDto> userReports = userRepoMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())          // alphabetical by username
                .map(e -> UserAccessReportDto.of(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        long elapsedMs = System.currentTimeMillis() - startMs;
        log.info("Access report for '{}' generated in {}ms: {} repos, {} users",
                org, elapsedMs, repositories.size(), userReports.size());

        return AccessReportResponse.builder()
                .organization(org)
                .generatedAt(Instant.now())
                .totalRepositories(repositories.size())
                .totalUsers(userReports.size())
                .users(userReports)
                .build();
    }

    /**
     * Evicts the cached report for the given organization so that the next call
     * to {@link #generateReport(String)} fetches fresh data from GitHub.
     *
     * <p><em>Note:</em> this method only evicts the cache entry.  The controller
     * is responsible for calling {@link #generateReport(String)} afterwards to
     * immediately re-populate the cache with fresh data.</p>
     *
     * @param org the GitHub organization login name
     */
    @CacheEvict(value = CacheConfig.ACCESS_REPORTS_CACHE, key = "#org")
    public void evictReport(String org) {
        log.info("Cache entry evicted for organization '{}'", org);
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Inverts the {@code repo → collaborators} map into a
     * {@code username → List<RepositoryAccessDto>} map.
     *
     * @param repoCollaborators map produced by the parallel fetch phase
     * @return user-centric map
     */
    private Map<String, List<RepositoryAccessDto>> buildUserRepoMap(
            Map<GithubRepository, List<GithubCollaborator>> repoCollaborators) {

        Map<String, List<RepositoryAccessDto>> userRepoMap = new HashMap<>();

        for (Map.Entry<GithubRepository, List<GithubCollaborator>> entry
                : repoCollaborators.entrySet()) {

            GithubRepository repo = entry.getKey();

            for (GithubCollaborator collaborator : entry.getValue()) {
                RepositoryAccessDto accessDto = RepositoryAccessDto.from(repo, collaborator);
                userRepoMap
                        .computeIfAbsent(collaborator.getLogin(), k -> new ArrayList<>())
                        .add(accessDto);
            }
        }

        return userRepoMap;
    }
}
