package com.github.accessreport.model.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * Represents a repository returned by the GitHub API.
 * Maps the relevant fields from {@code GET /orgs/{org}/repos}.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GithubRepository {

    private Long id;

    /** Short repository name, e.g. {@code "my-repo"}. */
    private String name;

    /** Fully qualified name, e.g. {@code "my-org/my-repo"}. */
    @JsonProperty("full_name")
    private String fullName;

    /** {@code true} if the repository is private. */
    @JsonProperty("private")
    private boolean privateRepo;

    private String description;

    /** Visibility: {@code "public"}, {@code "private"}, or {@code "internal"}. */
    private String visibility;

    @JsonProperty("html_url")
    private String htmlUrl;

    @JsonProperty("default_branch")
    private String defaultBranch;

    @JsonProperty("fork")
    private boolean fork;

    @JsonProperty("archived")
    private boolean archived;

    @JsonProperty("disabled")
    private boolean disabled;

    @JsonProperty("pushed_at")
    private String pushedAt;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("updated_at")
    private String updatedAt;
}
