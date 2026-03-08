package com.github.accessreport.util;

import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubPermissions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PermissionUtils unit tests")
class PermissionUtilsTest {

    @Test
    @DisplayName("null collaborator returns 'read'")
    void nullCollaborator_returnsRead() {
        assertThat(PermissionUtils.resolveHighestPermission(null)).isEqualTo("read");
    }

    @Test
    @DisplayName("role_name 'admin' is resolved correctly")
    void roleName_admin() {
        assertThat(PermissionUtils.resolveHighestPermission(collaboratorWithRole("admin")))
                .isEqualTo("admin");
    }

    @ParameterizedTest(name = "role_name ''{0}'' → ''{1}''")
    @CsvSource({
            "admin,    admin",
            "maintain, maintain",
            "write,    write",
            "push,     write",
            "triage,   triage",
            "read,     read",
            "pull,     read"
    })
    @DisplayName("role_name normalization")
    void roleName_normalization(String input, String expected) {
        assertThat(PermissionUtils.resolveHighestPermission(collaboratorWithRole(input.trim())))
                .isEqualTo(expected.trim());
    }

    @Test
    @DisplayName("admin flag takes highest priority when no role_name present")
    void permissionFlags_adminTakesPriority() {
        GithubPermissions perms = new GithubPermissions();
        perms.setAdmin(true);
        perms.setPush(true);
        perms.setPull(true);
        assertThat(PermissionUtils.resolveHighestPermission(collaboratorWithPerms(perms)))
                .isEqualTo("admin");
    }

    @Test
    @DisplayName("maintain flag is preferred over write when admin is false")
    void permissionFlags_maintainOverWrite() {
        GithubPermissions perms = new GithubPermissions();
        perms.setAdmin(false);
        perms.setMaintain(true);
        perms.setPush(true);
        assertThat(PermissionUtils.resolveHighestPermission(collaboratorWithPerms(perms)))
                .isEqualTo("maintain");
    }

    @Test
    @DisplayName("null permissions object defaults to 'read'")
    void nullPermissions_returnsRead() {
        GithubCollaborator collaborator = new GithubCollaborator();
        collaborator.setLogin("user");
        // permissions field is null
        assertThat(PermissionUtils.resolveHighestPermission(collaborator)).isEqualTo("read");
    }

    @ParameterizedTest(name = "permissionWeight(''{0}'') == {1}")
    @CsvSource({
            "admin,    5",
            "maintain, 4",
            "write,    3",
            "triage,   2",
            "read,     1",
            "unknown,  0"
    })
    @DisplayName("permissionWeight returns correct numeric weight")
    void permissionWeight(String permission, int expectedWeight) {
        assertThat(PermissionUtils.permissionWeight(permission.trim())).isEqualTo(expectedWeight);
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private GithubCollaborator collaboratorWithRole(String roleName) {
        GithubCollaborator c = new GithubCollaborator();
        c.setLogin("user");
        c.setRoleName(roleName);
        return c;
    }

    private GithubCollaborator collaboratorWithPerms(GithubPermissions perms) {
        GithubCollaborator c = new GithubCollaborator();
        c.setLogin("user");
        c.setPermissions(perms);
        return c;
    }
}
