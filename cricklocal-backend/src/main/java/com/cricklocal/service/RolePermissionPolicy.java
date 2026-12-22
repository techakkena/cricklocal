package com.cricklocal.service;

import com.cricklocal.entity.PermissionAction;
import com.cricklocal.entity.UserRole;

import java.util.Set;

/**
 * Platform-level permission boundaries for read-only roles.
 *
 * Role defaults and individual overrides are still managed in the database,
 * but PLAYER and VIEWER accounts can never use those settings to obtain
 * write permissions outside their permitted read-only modules.
 */
public final class RolePermissionPolicy {

    private static final Set<String> PLAYER_VIEW_MODULES = Set.of(
            "DASHBOARD",
            "TEAMS",
            "PLAYERS",
            "SERIES",
            "MATCHES",
            "MATCH_PREPARATION",
            "MATCH_CENTER",
            "LIVE_SCORING",
            "SCORECARDS",
            "STATISTICS",
            "LEADERBOARDS",
            "HISTORY"
    );

    private static final Set<String> VIEWER_VIEW_MODULES = Set.of(
            "DASHBOARD",
            "PLAYERS",
            "MATCHES",
            "MATCH_PREPARATION",
            "MATCH_CENTER",
            "LIVE_SCORING",
            "SCORECARDS",
            "HISTORY"
    );

    private RolePermissionPolicy() {
    }

    public static boolean isAllowed(
            UserRole role,
            String moduleKey,
            PermissionAction action) {

        if (role != UserRole.PLAYER && role != UserRole.VIEWER) {
            return true;
        }

        if (action != PermissionAction.VIEW || moduleKey == null) {
            return false;
        }

        return role == UserRole.PLAYER
                ? PLAYER_VIEW_MODULES.contains(moduleKey)
                : VIEWER_VIEW_MODULES.contains(moduleKey);
    }
}
