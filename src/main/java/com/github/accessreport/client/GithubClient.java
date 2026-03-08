package com.github.accessreport.client;

import com.github.accessreport.config.GithubProperties;
import com.github.accessreport.exception.GithubApiException;
import com.github.accessreport.exception.OrganizationNotFoundException;
import com.github.accessreport.exception.RateLimitExceededException;
import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Low-level GitHub REST API v3 client.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Handles HTTP authentication (Bearer token injected by the {@link RestClient} bean)</li>
 *   <li>Transparently paginates all list endpoints up to the configured page size</li>
 *   <li>Translates HTTP error codes into meaningful domain exceptions</li>
 * </ul>
 * </p>
 *
 * <p>This class is intentionally kept thin – it contains no business logic.
 * Higher-level orchestration (parallel fetching, aggregation) lives in
 * {@link com.github.accessreport.service.GithubApiService}.</p>
 */
@Slf4j
@Component
public class GithubClient {

    private final RestClient restClient;
    private final int perPage;

    public GithubClient(RestClient restClient, GithubProperties properties) {
        this.restClient = restClient;
        this.perPage = properties.getApi().getPerPage();
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Returns all repositories (public + private + internal) that belong to
     * the given organization.
     *
     * <p>Maps to {@code GET /orgs/{org}/repos?type=all}.</p>
     *
     * @param org the GitHub organization login name
     * @return unmodifiable list of repositories; never {@code null}
     * @throws OrganizationNotFoundException if the org does not exist or is inaccessible
     * @throws RateLimitExceededException    if the GitHub rate limit is exceeded
     * @throws GithubApiException            for any other GitHub API or network error
     */
    public List<GithubRepository> getOrganizationRepositories(String org) {
        log.info("Fetching all repositories for organization '{}'", org);
        return fetchAllPages("/orgs/" + org + "/repos?type=all",
                GithubRepository[].class, org, false);
    }

    /**
     * Returns all collaborators for the specified repository.
     *
     * <p>Maps to {@code GET /repos/{owner}/{repo}/collaborators?affiliation=all}.</p>
     *
     * <p>If the token lacks admin access to the repository, the call may return
     * HTTP 403. In that case an empty list is returned and a warning is logged
     * (non-fatal, partial results).</p>
     *
     * @param owner the owner / organization login
     * @param repo  the short repository name
     * @return unmodifiable list of collaborators; never {@code null}
     * @throws RateLimitExceededException if the GitHub rate limit is exceeded
     * @throws GithubApiException         for unrecoverable errors
     */
    public List<GithubCollaborator> getRepositoryCollaborators(String owner, String repo) {
        log.debug("Fetching collaborators for '{}/{}'", owner, repo);
        return fetchAllPages("/repos/" + owner + "/" + repo + "/collaborators?affiliation=all",
                GithubCollaborator[].class, owner + "/" + repo, true);
    }

    // ─── Pagination engine ────────────────────────────────────────────────────

    /**
     * Generic paginated fetcher.  Iterates through pages until a page with fewer
     * than {@code perPage} items is returned (indicating the last page).
     *
     * @param path         the API path, may already contain query params
     * @param responseType the array type used for JSON deserialization
     * @param resourceName human-readable resource name for logs and error messages
     * @param isOptional   when {@code true}, 403/404 errors return an empty list
     *                     instead of throwing an exception
     * @param <T>          item type
     * @return accumulated list of all items across all pages
     */
    private <T> List<T> fetchAllPages(String path, Class<T[]> responseType,
                                       String resourceName, boolean isOptional) {
        List<T> allItems = new ArrayList<>();
        int page = 1;
        String separator = path.contains("?") ? "&" : "?";

        while (true) {
            String url = path + separator + "per_page=" + perPage + "&page=" + page;

            try {
                T[] items = restClient.get()
                        .uri(url)
                        .retrieve()
                        .body(responseType);

                if (items == null || items.length == 0) {
                    break;
                }

                allItems.addAll(Arrays.asList(items));
                log.debug("Page {}: fetched {} item(s) from '{}'", page, items.length, path);

                if (items.length < perPage) {
                    break; // reached the last page
                }

                page++;

            } catch (HttpClientErrorException ex) {
                handleClientError(ex, resourceName, isOptional);
                break; // graceful stop after optional-error handling

            } catch (HttpServerErrorException ex) {
                throw new GithubApiException(
                        "GitHub server error (" + ex.getStatusCode() + ") while accessing '"
                                + resourceName + "': " + ex.getMessage(), ex);

            } catch (ResourceAccessException ex) {
                throw new GithubApiException(
                        "Network error while reaching GitHub API for '"
                                + resourceName + "': " + ex.getMessage(), ex);
            }
        }

        return Collections.unmodifiableList(allItems);
    }

    // ─── Error translation ────────────────────────────────────────────────────

    private void handleClientError(HttpClientErrorException ex,
                                    String resourceName, boolean isOptional) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());

        if (status == HttpStatus.UNAUTHORIZED) {
            throw new GithubApiException(
                    "GitHub authentication failed. Verify that GITHUB_TOKEN is set and "
                            + "has 'repo' and 'read:org' scopes.", ex);
        }

        if (status == HttpStatus.FORBIDDEN) {
            String body = ex.getResponseBodyAsString().toLowerCase();
            if (body.contains("rate limit") || body.contains("api rate limit exceeded")) {
                throw new RateLimitExceededException(
                        "GitHub API rate limit exceeded. Wait for the limit to reset "
                                + "or reduce 'github.api.max-concurrent-requests'.");
            }
            if (isOptional) {
                log.warn("Insufficient permissions to list collaborators for '{}'; skipping (empty result).",
                        resourceName);
                return;
            }
            throw new GithubApiException(
                    "Access forbidden to GitHub resource '" + resourceName + "'.", ex);
        }

        if (status == HttpStatus.NOT_FOUND) {
            if (isOptional) {
                log.debug("Resource '{}' not found; returning empty result.", resourceName);
                return;
            }
            throw new OrganizationNotFoundException(
                    "GitHub organization or resource not found: '" + resourceName
                            + "'. Check the organization name and token permissions.");
        }

        throw new GithubApiException(
                "Unexpected GitHub API error " + ex.getStatusCode()
                        + " for '" + resourceName + "': " + ex.getMessage(), ex);
    }
}
