package com.github.accessreport.model.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * Represents a collaborator returned by {@code GET /repos/{owner}/{repo}/collaborators}.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GithubCollaborator {

    private Long id;

    /** GitHub username. */
    private String login;

    /** Account type: {@code "User"} or {@code "Bot"}. */
    private String type;

    @JsonProperty("site_admin")
    private boolean siteAdmin;

    @JsonProperty("avatar_url")
    private String avatarUrl;

    @JsonProperty("html_url")
    private String htmlUrl;

    /**
     * Detailed permission flags.
     * Present when the caller has admin access to the repository.
     */
    private GithubPermissions permissions;

    /**
     * Human-readable role name returned by GitHub, e.g. {@code "admin"},
     * {@code "maintain"}, {@code "write"}, {@code "triage"}, {@code "read"}.
     * Preferred over individual permission flags when available.
     */
    @JsonProperty("role_name")
    private String roleName;
}
