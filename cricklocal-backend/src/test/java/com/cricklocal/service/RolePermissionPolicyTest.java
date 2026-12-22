package com.cricklocal.service;

import com.cricklocal.entity.PermissionAction;
import com.cricklocal.entity.UserRole;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RolePermissionPolicyTest {

    @Test
    void playerCanViewTheDefaultCricketModules() {
        List<String> modules = List.of(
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

        for (String module : modules) {
            assertTrue(
                    RolePermissionPolicy.isAllowed(
                            UserRole.PLAYER,
                            module,
                            PermissionAction.VIEW
                    ),
                    "PLAYER should be allowed to view " + module
            );
        }
    }

    @Test
    void playerCannotCreateEditDeleteOrApprove() {
        for (PermissionAction action : PermissionAction.values()) {
            if (action == PermissionAction.VIEW) {
                continue;
            }

            assertFalse(
                    RolePermissionPolicy.isAllowed(
                            UserRole.PLAYER,
                            "TEAMS",
                            action
                    ),
                    "PLAYER must not receive " + action + " access"
            );
        }
    }

    @Test
    void playerCannotViewAdministrativeOrSensitiveModules() {
        for (String module : List.of(
                "GLOBAL_PLAYERS",
                "LOCAL_PLAYERS",
                "PLAYER_REGISTRATIONS",
                "SETTINGS"
        )) {
            assertFalse(
                    RolePermissionPolicy.isAllowed(
                            UserRole.PLAYER,
                            module,
                            PermissionAction.VIEW
                    ),
                    "PLAYER must not view " + module
            );
        }
    }

    @Test
    void viewerPolicyRemainsRestrictedToItsExistingModules() {
        assertTrue(RolePermissionPolicy.isAllowed(
                UserRole.VIEWER,
                "MATCH_CENTER",
                PermissionAction.VIEW
        ));
        assertFalse(RolePermissionPolicy.isAllowed(
                UserRole.VIEWER,
                "STATISTICS",
                PermissionAction.VIEW
        ));
        assertFalse(RolePermissionPolicy.isAllowed(
                UserRole.VIEWER,
                "MATCH_CENTER",
                PermissionAction.EDIT
        ));
    }

    @Test
    void adminRolesAreNotRestrictedByTheReadOnlyPolicy() {
        assertTrue(RolePermissionPolicy.isAllowed(
                UserRole.ADMIN,
                "TEAMS",
                PermissionAction.CREATE
        ));
        assertTrue(RolePermissionPolicy.isAllowed(
                UserRole.SUPER_ADMIN,
                "SETTINGS",
                PermissionAction.DELETE
        ));
    }
}
