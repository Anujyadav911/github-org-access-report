package com.github.accessreport.util;

import com.github.accessreport.model.github.GithubCollaborator;
import com.github.accessreport.model.github.GithubPermissions;

/**
 * Utility methods for resolving a GitHub collaborator's effective permission level.
 *
 * <p>Permission hierarchy (highest to lowest):
 * {@code admin > maintain > write > triage > read}</p>
 */
public final class PermissionUtils {

    private PermissionUtils() {
        // utility class
    }

    /**
     * Returns the single highest permission string for the given collaborator.
     *
     * <p>Prefers the {@code role_name} field returned directly by the GitHub API
     * when available (more reliable). Falls back to inspecting individual
     * permission flags when {@code role_name} is absent.</p>
     *
     * @param collaborator the collaborator object from the GitHub API
     * @return one of: {@code "admin"}, {@code "maintain"}, {@code "write"},
     *         {@code "triage"}, {@code "read"}
     */
    public static String resolveHighestPermission(GithubCollaborator collaborator) {
        if (collaborator == null) {
            return "read";
        }
        if (collaborator.getRoleName() != null && !collaborator.getRoleName().isBlank()) {
            return normalizeRoleName(collaborator.getRoleName());
        }
        return resolveFromFlags(collaborator.getPermissions());
    }

    /**
     * Returns a numeric weight for a permission string to allow ordering.
     * Higher numbers represent more permissive access.
     *
     * @param permission the permission string
     * @return weight between 1 (read) and 5 (admin), or 0 for unknown values
     */
    public static int permissionWeight(String permission) {
        if (permission == null) return 0;
        return switch (permission.toLowerCase()) {
            case "admin"    -> 5;
            case "maintain" -> 4;
            case "write"    -> 3;
            case "triage"   -> 2;
            case "read"     -> 1;
            default         -> 0;
        };
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private static String resolveFromFlags(GithubPermissions p) {
        if (p == null) return "read";
        if (Boolean.TRUE.equals(p.getAdmin()))    return "admin";
        if (Boolean.TRUE.equals(p.getMaintain())) return "maintain";
        if (Boolean.TRUE.equals(p.getPush()))     return "write";
        if (Boolean.TRUE.equals(p.getTriage()))   return "triage";
        return "read";
    }

    private static String normalizeRoleName(String roleName) {
        return switch (roleName.toLowerCase()) {
            case "admin"            -> "admin";
            case "maintain"         -> "maintain";
            case "write", "push"    -> "write";
            case "triage"           -> "triage";
            case "read", "pull"     -> "read";
            default                 -> roleName.toLowerCase();
        };
    }
}
