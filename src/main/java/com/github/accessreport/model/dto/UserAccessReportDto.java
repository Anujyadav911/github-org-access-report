package com.github.accessreport.model.dto;

import lombok.Builder;
import lombok.Value;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Aggregated access information for a single GitHub user.
 */
@Value
@Builder
public class UserAccessReportDto {

    /** GitHub username. */
    String username;

    /** Number of repositories this user can access. */
    int repositoryCount;

    /** List of repositories, sorted alphabetically by name. */
    List<RepositoryAccessDto> repositories;

    /**
     * Factory method that constructs a {@link UserAccessReportDto} from raw data,
     * sorting the repository list alphabetically by repository name.
     *
     * @param username the GitHub username
     * @param repos    the unsorted list of repository access entries
     * @return a fully populated DTO
     */
    public static UserAccessReportDto of(String username, List<RepositoryAccessDto> repos) {
        List<RepositoryAccessDto> sorted = repos.stream()
                .sorted(Comparator.comparing(RepositoryAccessDto::getName))
                .collect(Collectors.toList());

        return UserAccessReportDto.builder()
                .username(username)
                .repositoryCount(sorted.size())
                .repositories(sorted)
                .build();
    }
}
