package com.cricklocal.service;

import com.cricklocal.dto.UserPermissionResponse;
import com.cricklocal.entity.PermissionAction;
import com.cricklocal.entity.PermissionModule;
import com.cricklocal.entity.RolePermission;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.PermissionModuleRepository;
import com.cricklocal.repository.RolePermissionRepository;
import com.cricklocal.repository.UserPermissionOverrideRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PermissionServiceAdminTrialTest {

    @Test
    void expiredAdminCannotPerformWriteActions() {
        PermissionModuleRepository moduleRepository = mock(PermissionModuleRepository.class);
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        UserPermissionOverrideRepository overrideRepository = mock(UserPermissionOverrideRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);

        User admin = new User();
        admin.setRole(UserRole.ADMIN);
        admin.setAccountStatus(UserAccountStatus.ACTIVE);
        admin.setActive(true);

        when(adminAccessService.hasActiveAdminAccess(admin)).thenReturn(false);

        PermissionService permissionService = new PermissionService(
                moduleRepository,
                rolePermissionRepository,
                overrideRepository,
                adminAccessService
        );

        assertFalse(permissionService.hasPermission(
                admin,
                "TEAMS",
                PermissionAction.CREATE
        ));
        assertFalse(permissionService.hasPermission(
                admin,
                "MATCHES",
                PermissionAction.EDIT
        ));
        assertFalse(permissionService.hasPermission(
                admin,
                "LIVE_SCORING",
                PermissionAction.DELETE
        ));

        verify(adminAccessService, org.mockito.Mockito.times(3))
                .hasActiveAdminAccess(admin);
        verifyNoInteractions(moduleRepository, rolePermissionRepository, overrideRepository);
    }

    @Test
    void expiredAdminCanStillViewExistingRecords() {
        PermissionModuleRepository moduleRepository = mock(PermissionModuleRepository.class);
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        UserPermissionOverrideRepository overrideRepository = mock(UserPermissionOverrideRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);

        User admin = new User();
        admin.setRole(UserRole.ADMIN);
        admin.setAccountStatus(UserAccountStatus.ACTIVE);
        admin.setActive(true);

        PermissionModule module = new PermissionModule("TEAMS", "Teams");
        RolePermission viewPermission = new RolePermission();
        viewPermission.setRole(UserRole.ADMIN);
        viewPermission.setModule(module);
        viewPermission.setAction(PermissionAction.VIEW);
        viewPermission.setAllowed(true);

        when(adminAccessService.hasActiveAdminAccess(admin)).thenReturn(false);
        when(moduleRepository.findByModuleKey("TEAMS")).thenReturn(java.util.Optional.of(module));
        when(overrideRepository.findByUser_IdAndModule_ModuleKeyAndAction(
                null, "TEAMS", PermissionAction.VIEW
        )).thenReturn(java.util.Optional.empty());
        when(rolePermissionRepository.findByRoleAndModule_ModuleKeyAndAction(
                UserRole.ADMIN, "TEAMS", PermissionAction.VIEW
        )).thenReturn(java.util.Optional.of(viewPermission));

        PermissionService permissionService = new PermissionService(
                moduleRepository,
                rolePermissionRepository,
                overrideRepository,
                adminAccessService
        );

        assertTrue(permissionService.hasPermission(
                admin,
                "TEAMS",
                PermissionAction.VIEW
        ));
    }

    @Test
    void activePlayerStandardTrialUsesAdminDefaultsForCreatePermissions() {
        PermissionModuleRepository moduleRepository = mock(PermissionModuleRepository.class);
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        UserPermissionOverrideRepository overrideRepository = mock(UserPermissionOverrideRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);

        User player = new User();
        player.setRole(UserRole.PLAYER);
        player.setAccountStatus(UserAccountStatus.ACTIVE);
        player.setActive(true);

        PermissionModule module = new PermissionModule("TEAMS", "Teams");
        RolePermission adminCreate = new RolePermission();
        adminCreate.setRole(UserRole.ADMIN);
        adminCreate.setModule(module);
        adminCreate.setAction(PermissionAction.CREATE);
        adminCreate.setAllowed(true);

        when(adminAccessService.hasActiveStandardTrial(player)).thenReturn(true);
        when(moduleRepository.findByModuleKey("TEAMS")).thenReturn(Optional.of(module));
        when(overrideRepository.findByUser_IdAndModule_ModuleKeyAndAction(
                null, "TEAMS", PermissionAction.CREATE
        )).thenReturn(Optional.empty());
        when(rolePermissionRepository.findByRoleAndModule_ModuleKeyAndAction(
                UserRole.ADMIN, "TEAMS", PermissionAction.CREATE
        )).thenReturn(Optional.of(adminCreate));

        PermissionService permissionService = new PermissionService(
                moduleRepository,
                rolePermissionRepository,
                overrideRepository,
                adminAccessService
        );

        assertTrue(permissionService.hasPermission(
                player,
                "TEAMS",
                PermissionAction.CREATE
        ));
    }

    @Test
    void activePlayerStandardTrialReturnsAdminCreatePermissionsToTheFrontend() {
        PermissionModuleRepository moduleRepository = mock(PermissionModuleRepository.class);
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        UserPermissionOverrideRepository overrideRepository = mock(UserPermissionOverrideRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);

        User player = new User();
        player.setRole(UserRole.PLAYER);
        player.setAccountStatus(UserAccountStatus.ACTIVE);
        player.setActive(true);

        List<PermissionModule> modules = List.of(
                new PermissionModule("TEAMS", "Teams"),
                new PermissionModule("PLAYERS", "Players"),
                new PermissionModule("MATCHES", "Matches")
        );

        List<RolePermission> adminCreatePermissions = modules.stream()
                .map(module -> {
                    RolePermission permission = new RolePermission();
                    permission.setRole(UserRole.ADMIN);
                    permission.setModule(module);
                    permission.setAction(PermissionAction.CREATE);
                    permission.setAllowed(true);
                    return permission;
                })
                .toList();

        when(adminAccessService.hasActiveStandardTrial(player)).thenReturn(true);
        when(moduleRepository.findByActiveTrueOrderByIdAsc()).thenReturn(modules);
        when(rolePermissionRepository.findByRole(UserRole.ADMIN))
                .thenReturn(adminCreatePermissions);
        when(overrideRepository.findByUser_Id(null)).thenReturn(List.of());

        PermissionService permissionService = new PermissionService(
                moduleRepository,
                rolePermissionRepository,
                overrideRepository,
                adminAccessService
        );

        UserPermissionResponse response =
                permissionService.getEffectivePermissions(player);

        assertEquals(UserRole.PLAYER, response.role());
        for (String moduleKey : List.of("TEAMS", "PLAYERS", "MATCHES")) {
            assertTrue(response.permissions().stream().anyMatch(permission ->
                    permission.moduleKey().equals(moduleKey)
                            && permission.action() == PermissionAction.CREATE
                            && Boolean.TRUE.equals(permission.effective())
            ), "Active standard trial should enable " + moduleKey + ".CREATE");
        }
    }


    @Test
    void expiredPlayerStandardTrialReturnsToReadOnlyPermissions() {
        PermissionModuleRepository moduleRepository = mock(PermissionModuleRepository.class);
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        UserPermissionOverrideRepository overrideRepository = mock(UserPermissionOverrideRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);

        User player = new User();
        player.setRole(UserRole.PLAYER);
        player.setAccountStatus(UserAccountStatus.ACTIVE);
        player.setActive(true);

        when(adminAccessService.hasActiveStandardTrial(player)).thenReturn(false);

        PermissionService permissionService = new PermissionService(
                moduleRepository,
                rolePermissionRepository,
                overrideRepository,
                adminAccessService
        );

        assertFalse(permissionService.hasPermission(
                player,
                "TEAMS",
                PermissionAction.CREATE
        ));
        verifyNoInteractions(moduleRepository, rolePermissionRepository, overrideRepository);
    }

}
