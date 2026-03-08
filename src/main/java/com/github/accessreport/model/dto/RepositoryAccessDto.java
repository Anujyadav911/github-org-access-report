package com.github.accessreport.model.dto;

import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubRepository;
import com.github.accessreport.util.PermissionUtils;
import lombok.Builder;
import lombok.Value;

/**
 * Represents a single repository entry within a user's access report.
 */
@Value
@Builder
public class RepositoryAccessDto {

    /** Short repository name, e.g. {@code "my-repo"}. */
    String name;

    /** Fully qualified name, e.g. {@code "my-org/my-repo"}. */
    String fullName;

    /** {@code true} if the repository is private. */
    boolean privateRepo;

    /** {@code true} if the repository has been archived (read-only). */
    boolean archived;

    /** Visibility string: {@code "public"}, {@code "private"}, or {@code "internal"}. */
    String visibility;

    /**
     * Resolved permission level for this user.
     * One of: {@code "admin"}, {@code "maintain"}, {@code "write"},
     * {@code "triage"}, {@code "read"}.
     */
    String permission;

    /** URL to the repository on GitHub. */
    String htmlUrl;

    /**
     * Factory method that builds a {@link RepositoryAccessDto} from a
     * {@link GithubRepository} and its corresponding {@link GithubCollaborator}.
     *
     * @param repo         the repository metadata
     * @param collaborator the collaborator record including permissions
     * @return populated DTO
     */
    public static RepositoryAccessDto from(GithubRepository repo, GithubCollaborator collaborator) {
        return RepositoryAccessDto.builder()
                .name(repo.getName())
                .fullName(repo.getFullName())
                .privateRepo(repo.isPrivateRepo())
                .archived(repo.isArchived())
                .visibility(repo.getVisibility())
                .permission(PermissionUtils.resolveHighestPermission(collaborator))
                .htmlUrl(repo.getHtmlUrl())
                .build();
    }
}
