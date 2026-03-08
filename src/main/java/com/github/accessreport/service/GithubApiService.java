package com.github.accessreport.service;

import com.github.accessreport.client.GithubClient;
import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * Orchestrates calls to the GitHub API, including parallel fetching of
 * repository collaborators to meet the scale requirement of 100+ repositories.
 *
 * <p><b>Concurrency model:</b> For each repository, a {@link CompletableFuture}
 * is submitted to the {@code githubApiExecutor} thread pool.  All futures run
 * concurrently (up to the pool size), dramatically reducing total wall-clock
 * time compared with sequential fetching.  Individual failures are isolated:
 * if collaborator retrieval fails for one repository, the remaining results are
 * still returned (partial result with a warning log).</p>
 */
@Slf4j
@Service
public class GithubApiService {

    /** Timeout for the entire parallel collaborator-fetch phase. */
    private static final long FETCH_TIMEOUT_MINUTES = 10;

    private final GithubClient githubClient;
    private final ThreadPoolTaskExecutor githubApiExecutor;

    public GithubApiService(GithubClient githubClient,
                             ThreadPoolTaskExecutor githubApiExecutor) {
        this.githubClient = githubClient;
        this.githubApiExecutor = githubApiExecutor;
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Fetches the complete list of repositories for the given GitHub organization.
     *
     * @param org the GitHub organization login name
     * @return all repositories (paginated automatically)
     */
    public List<GithubRepository> getOrganizationRepositories(String org) {
        return githubClient.getOrganizationRepositories(org);
    }

    /**
     * Fetches collaborators for every repository in parallel and returns a map
     * of {@code repository → collaborators}.
     *
     * <p>Design decisions:
     * <ul>
     *   <li>One {@link CompletableFuture} per repository, submitted to the
     *       bounded {@code githubApiExecutor} thread pool.</li>
     *   <li>Failures for individual repositories are caught via
     *       {@code exceptionally()}: an empty list is substituted so the overall
     *       report still contains all other repositories.</li>
     *   <li>A {@value FETCH_TIMEOUT_MINUTES}-minute global timeout prevents
     *       indefinite blocking for very large organizations; partial results
     *       are returned if the timeout fires.</li>
     * </ul>
     * </p>
     *
     * @param org          the GitHub organization login name
     * @param repositories the repositories whose collaborators are to be fetched
     * @return map from repository to its collaborator list
     */
    public Map<GithubRepository, List<GithubCollaborator>> fetchAllRepoCollaborators(
            String org, List<GithubRepository> repositories) {

        if (repositories.isEmpty()) {
            return Collections.emptyMap();
        }

        log.info("Fetching collaborators for {} repositories in parallel (pool size: {})",
                repositories.size(), githubApiExecutor.getCorePoolSize());

        // Submit one future per repository
        List<CompletableFuture<Map.Entry<GithubRepository, List<GithubCollaborator>>>> futures =
                repositories.stream()
                        .map(repo -> CompletableFuture
                                .supplyAsync(
                                        () -> fetchCollaboratorsEntry(org, repo),
                                        githubApiExecutor)
                                .exceptionally(ex -> {
                                    log.warn("Failed to fetch collaborators for '{}/{}': {}",
                                            org, repo.getName(), ex.getMessage());
                                    return Map.entry(repo, Collections.emptyList());
                                }))
                        .collect(Collectors.toList());

        // Wait for all futures with a global timeout
        waitForCompletion(futures, org);

        // Collect completed (non-exceptional) futures
        return futures.stream()
                .filter(CompletableFuture::isDone)
                .map(future -> {
                    try {
                        return future.getNow(null);
                    } catch (Exception ex) {
                        log.warn("Error reading future result: {}", ex.getMessage());
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private Map.Entry<GithubRepository, List<GithubCollaborator>> fetchCollaboratorsEntry(
            String org, GithubRepository repo) {
        List<GithubCollaborator> collaborators =
                githubClient.getRepositoryCollaborators(org, repo.getName());
        log.debug("Fetched {} collaborator(s) for '{}/{}'",
                collaborators.size(), org, repo.getName());
        return Map.entry(repo, collaborators);
    }

    private void waitForCompletion(
            List<CompletableFuture<Map.Entry<GithubRepository, List<GithubCollaborator>>>> futures,
            String org) {

        CompletableFuture<Void> allOf =
                CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        try {
            allOf.get(FETCH_TIMEOUT_MINUTES, TimeUnit.MINUTES);
        } catch (TimeoutException ex) {
            log.warn("Timed out waiting for collaborator fetch for '{}' after {} min. "
                    + "Returning partial results.", org, FETCH_TIMEOUT_MINUTES);
        } catch (ExecutionException ex) {
            log.error("Execution error during collaborator fetch for '{}': {}",
                    org, ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.error("Interrupted while waiting for collaborator fetch for '{}'", org);
        }
    }
}
