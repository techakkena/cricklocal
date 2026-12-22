package com.cricklocal.service;

import com.cricklocal.entity.PermissionAction;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.PermissionModuleRepository;
import com.cricklocal.repository.RolePermissionRepository;
import com.cricklocal.repository.UserPermissionOverrideRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
