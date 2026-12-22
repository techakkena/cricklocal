package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.UserPermissionOverrideRepository;
import com.cricklocal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

class AdminUserServiceTest {

    @Test
    void superAdminCanPromotePlayerWithoutSeparateAdminEntitlement() {
        UserRepository userRepository = mock(UserRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);
        AdminRoleHistoryService adminRoleHistoryService = mock(AdminRoleHistoryService.class);
        UserPermissionOverrideRepository overrideRepository =
                mock(UserPermissionOverrideRepository.class);

        User player = activeUser(UserRole.PLAYER);
        User superAdmin = activeUser(UserRole.SUPER_ADMIN);
        when(userRepository.findById(42L)).thenReturn(Optional.of(player));
        when(userRepository.save(player)).thenReturn(player);

        AdminUserService service = new AdminUserService(
                userRepository,
                adminAccessService,
                adminRoleHistoryService,
                overrideRepository
        );

        User promoted = service.approveAdmin(42L, superAdmin);

        assertEquals(UserRole.ADMIN, promoted.getRole());
        verify(adminAccessService, never()).hasActiveAdminAccess(superAdmin);
        ArgumentCaptor<Instant> startsAt = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> expiresAt = ArgumentCaptor.forClass(Instant.class);
        verify(adminAccessService).activateAdminAccess(
                eq(player),
                startsAt.capture(),
                expiresAt.capture()
        );
        assertEquals(90L, Duration.between(startsAt.getValue(), expiresAt.getValue()).toDays());
        verify(overrideRepository).deleteByUser_Id(player.getId());
        verify(adminRoleHistoryService).startAdminPeriod(
                same(player),
                same(superAdmin),
                any(Instant.class)
        );
    }

    @Test
    void adminCannotPromotePlayerEvenWithActiveAdminEntitlement() {
        UserRepository userRepository = mock(UserRepository.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);
        AdminRoleHistoryService adminRoleHistoryService = mock(AdminRoleHistoryService.class);
        UserPermissionOverrideRepository overrideRepository =
                mock(UserPermissionOverrideRepository.class);
        User admin = activeUser(UserRole.ADMIN);

        when(adminAccessService.hasActiveAdminAccess(admin)).thenReturn(true);

        AdminUserService service = new AdminUserService(
                userRepository,
                adminAccessService,
                adminRoleHistoryService,
                overrideRepository
        );

        assertThrows(
                AccessDeniedException.class,
                () -> service.approveAdmin(42L, admin)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(adminAccessService);
        verifyNoInteractions(adminRoleHistoryService);
        verifyNoInteractions(overrideRepository);
    }

    private User activeUser(UserRole role) {
        User user = new User();
        user.setRole(role);
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);
        return user;
    }
}
