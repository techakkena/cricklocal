package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class AdminUserAuthorizationServiceTest {

    private AuthenticationService authenticationService;
    private AdminAccessService adminAccessService;
    private AdminUserAuthorizationService authorizationService;

    @BeforeEach
    void setUp() {
        authenticationService = mock(AuthenticationService.class);
        adminAccessService = mock(AdminAccessService.class);
        authorizationService = new AdminUserAuthorizationService(
                authenticationService,
                adminAccessService
        );
    }

    @Test
    void activeSuperAdminCanManageRolesAndPromoteWithoutAdminEntitlement() {
        User superAdmin = activeUser(UserRole.SUPER_ADMIN);
        Authentication authentication = authenticationFor(superAdmin);

        assertTrue(authorizationService.canManageRoles(authentication));
        assertTrue(authorizationService.canPromotePlayers(authentication));
        assertSame(superAdmin, authorizationService.requirePromotionActor(authentication));

        verifyNoInteractions(adminAccessService);
    }

    @Test
    void activeAdminCanPromotePlayersOnlyWhenAdminEntitlementIsActive() {
        User admin = activeUser(UserRole.ADMIN);
        Authentication authentication = authenticationFor(admin);
        when(adminAccessService.hasActiveAdminAccess(admin)).thenReturn(true);

        assertTrue(authorizationService.canPromotePlayers(authentication));
        assertFalse(authorizationService.canManageRoles(authentication));

        verify(adminAccessService).hasActiveAdminAccess(admin);
    }

    @Test
    void adminWithoutActiveEntitlementCannotPromotePlayers() {
        User admin = activeUser(UserRole.ADMIN);
        Authentication authentication = authenticationFor(admin);
        when(adminAccessService.hasActiveAdminAccess(admin)).thenReturn(false);

        assertFalse(authorizationService.canPromotePlayers(authentication));
        assertFalse(authorizationService.canManageRoles(authentication));
    }

    @Test
    void inactiveSuperAdminCannotManageRolesOrPromotePlayers() {
        User superAdmin = activeUser(UserRole.SUPER_ADMIN);
        superAdmin.setActive(false);
        Authentication authentication = authenticationFor(superAdmin);

        assertFalse(authorizationService.canManageRoles(authentication));
        assertFalse(authorizationService.canPromotePlayers(authentication));

        verifyNoInteractions(adminAccessService);
    }

    private Authentication authenticationFor(User user) {
        OAuth2User principal = mock(OAuth2User.class);
        Authentication authentication = mock(Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationService.getUserForGoogleLogin(principal)).thenReturn(user);
        return authentication;
    }

    private User activeUser(UserRole role) {
        User user = new User();
        user.setRole(role);
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);
        return user;
    }
}
