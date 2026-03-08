package com.github.accessreport.service;

import com.github.accessreport.model.dto.AccessReportResponse;
import com.github.accessreport.model.dto.UserAccessReportDto;
import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubPermissions;
import com.github.accessreport.model.github.GithubRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccessReportService unit tests")
class AccessReportServiceTest {

    @Mock
    private GithubApiService githubApiService;

    @InjectMocks
    private AccessReportService accessReportService;

    // ─── Fixtures ──────────────────────────────────────────────────────────────

    private GithubRepository publicRepo;
    private GithubRepository privateRepo;
    private GithubCollaborator alice;    // admin
    private GithubCollaborator bob;      // read-only

    @BeforeEach
    void setUp() {
        publicRepo = buildRepo(1L, "api-gateway", "test-org/api-gateway", false, "public");
        privateRepo = buildRepo(2L, "billing-service", "test-org/billing-service", true, "private");

        alice = buildCollaborator("alice", true, false, false); // admin
        bob   = buildCollaborator("bob",  false, false, true);  // read only
    }

    // ─── Tests ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("report aggregates users across multiple repositories correctly")
    void generateReport_aggregatesUsersAndRepositories() {
        when(githubApiService.getOrganizationRepositories("test-org"))
                .thenReturn(List.of(publicRepo, privateRepo));
        when(githubApiService.fetchAllRepoCollaborators(eq("test-org"), any()))
                .thenReturn(Map.of(
                        publicRepo,  List.of(alice, bob),
                        privateRepo, List.of(alice)
                ));

        AccessReportResponse report = accessReportService.generateReport("test-org");

        assertThat(report.getOrganization()).isEqualTo("test-org");
        assertThat(report.getTotalRepositories()).isEqualTo(2);
        assertThat(report.getTotalUsers()).isEqualTo(2);

        UserAccessReportDto aliceReport = findUser(report, "alice");
        assertThat(aliceReport.getRepositoryCount()).isEqualTo(2);
        assertThat(aliceReport.getRepositories())
                .extracting("name")
                .containsExactlyInAnyOrder("api-gateway", "billing-service");
        assertThat(aliceReport.getRepositories())
                .extracting("permission")
                .allMatch("admin"::equals);

        UserAccessReportDto bobReport = findUser(report, "bob");
        assertThat(bobReport.getRepositoryCount()).isEqualTo(1);
        assertThat(bobReport.getRepositories())
                .extracting("permission")
                .containsOnly("read");
    }

    @Test
    @DisplayName("report users are sorted alphabetically by username")
    void generateReport_usersSortedAlphabetically() {
        when(githubApiService.getOrganizationRepositories("test-org"))
                .thenReturn(List.of(publicRepo));

        GithubCollaborator charlie = buildCollaborator("charlie", false, false, true);
        GithubCollaborator zara    = buildCollaborator("zara",    false, false, true);

        when(githubApiService.fetchAllRepoCollaborators(eq("test-org"), any()))
                .thenReturn(Map.of(publicRepo, List.of(zara, charlie, alice, bob)));

        AccessReportResponse report = accessReportService.generateReport("test-org");

        assertThat(report.getUsers())
                .extracting(UserAccessReportDto::getUsername)
                .containsExactly("alice", "bob", "charlie", "zara");
    }

    @Test
    @DisplayName("repositories within a user entry are sorted alphabetically by name")
    void generateReport_repositoriesSortedAlphabetically() {
        GithubRepository repoZ = buildRepo(3L, "zoo-service", "test-org/zoo-service", false, "public");
        GithubRepository repoA = buildRepo(4L, "auth-service", "test-org/auth-service", false, "public");

        when(githubApiService.getOrganizationRepositories("test-org"))
                .thenReturn(List.of(repoZ, repoA));
        when(githubApiService.fetchAllRepoCollaborators(eq("test-org"), any()))
                .thenReturn(Map.of(
                        repoZ, List.of(alice),
                        repoA, List.of(alice)
                ));

        AccessReportResponse report = accessReportService.generateReport("test-org");

        UserAccessReportDto aliceReport = findUser(report, "alice");
        assertThat(aliceReport.getRepositories())
                .extracting("name")
                .containsExactly("auth-service", "zoo-service");
    }

    @Test
    @DisplayName("report returns empty when organization has no repositories")
    void generateReport_emptyOrganization() {
        when(githubApiService.getOrganizationRepositories("empty-org"))
                .thenReturn(List.of());
        when(githubApiService.fetchAllRepoCollaborators(eq("empty-org"), any()))
                .thenReturn(Map.of());

        AccessReportResponse report = accessReportService.generateReport("empty-org");

        assertThat(report.getTotalRepositories()).isZero();
        assertThat(report.getTotalUsers()).isZero();
        assertThat(report.getUsers()).isEmpty();
    }

    @Test
    @DisplayName("evictReport delegates to CacheEvict annotation on the method")
    void evictReport_doesNotThrow() {
        // evictReport should be callable without errors (the @CacheEvict is applied
        // by the Spring proxy in integration, here we just verify no exception is thrown)
        accessReportService.evictReport("test-org");
        // No assertion needed – the test passes if no exception is thrown
    }

    @Test
    @DisplayName("private repository flag is preserved in the report")
    void generateReport_preservesPrivateFlag() {
        when(githubApiService.getOrganizationRepositories("test-org"))
                .thenReturn(List.of(privateRepo));
        when(githubApiService.fetchAllRepoCollaborators(eq("test-org"), any()))
                .thenReturn(Map.of(privateRepo, List.of(alice)));

        AccessReportResponse report = accessReportService.generateReport("test-org");

        assertThat(findUser(report, "alice").getRepositories())
                .extracting("privateRepo")
                .containsOnly(true);
    }

    @Test
    @DisplayName("githubApiService is called once per report generation")
    void generateReport_callsServiceOnce() {
        when(githubApiService.getOrganizationRepositories("test-org"))
                .thenReturn(List.of(publicRepo));
        when(githubApiService.fetchAllRepoCollaborators(eq("test-org"), any()))
                .thenReturn(Map.of(publicRepo, List.of(alice)));

        accessReportService.generateReport("test-org");

        verify(githubApiService).getOrganizationRepositories("test-org");
        verify(githubApiService).fetchAllRepoCollaborators(eq("test-org"), any());
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private GithubRepository buildRepo(Long id, String name, String fullName,
                                        boolean isPrivate, String visibility) {
        GithubRepository repo = new GithubRepository();
        repo.setId(id);
        repo.setName(name);
        repo.setFullName(fullName);
        repo.setPrivateRepo(isPrivate);
        repo.setVisibility(visibility);
        repo.setHtmlUrl("https://github.com/" + fullName);
        return repo;
    }

    private GithubCollaborator buildCollaborator(String login,
                                                   boolean admin,
                                                   boolean push,
                                                   boolean pull) {
        GithubPermissions perms = new GithubPermissions();
        perms.setAdmin(admin);
        perms.setPush(push || admin);
        perms.setPull(pull || push || admin);

        GithubCollaborator collaborator = new GithubCollaborator();
        collaborator.setLogin(login);
        collaborator.setType("User");
        collaborator.setPermissions(perms);
        return collaborator;
    }

    private UserAccessReportDto findUser(AccessReportResponse report, String username) {
        return report.getUsers().stream()
                .filter(u -> u.getUsername().equals(username))
                .findFirst()
                .orElseThrow(() -> new AssertionError("User '" + username + "' not found in report"));
    }
}
