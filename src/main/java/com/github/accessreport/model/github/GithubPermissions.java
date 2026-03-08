package com.github.accessreport.model.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * Represents the permission flags returned for a repository collaborator.
 * All flags are cumulative – a user with {@code admin=true} implicitly has all
 * lower-level permissions as well.
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GithubPermissions {

    /** Full administrative access (manage settings, delete repository). */
    private Boolean admin;

    /** Maintain access (manage issues/PRs/releases, no destructive actions). */
    private Boolean maintain;

    /** Write access (push code, manage issues and PRs). */
    private Boolean push;

    /** Triage access (manage issues and PRs, no write). */
    private Boolean triage;

    /** Read access (clone and view). */
    private Boolean pull;
}
