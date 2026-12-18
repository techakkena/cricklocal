package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service("adminUserAuthorizationService")
public class AdminUserAuthorizationService {

    private final AuthenticationService authenticationService;
    private final AdminAccessService adminAccessService;
    private final SuperAdminAuthorizationService superAdminAuthorizationService;

    public AdminUserAuthorizationService(
            AuthenticationService authenticationService,
            AdminAccessService adminAccessService,
            SuperAdminAuthorizationService superAdminAuthorizationService
    ) {
        this.authenticationService = authenticationService;
        this.adminAccessService = adminAccessService;
        this.superAdminAuthorizationService = superAdminAuthorizationService;
    }

    public boolean canPromotePlayers(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        return canPromote(actor, authentication);
    }

    public User requirePromotionActor(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        if (!canPromote(actor, authentication)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only an active Admin or Super Admin can promote players to Admin");
        }
        return actor;
    }

    private User authenticatedUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return null;
        }

        try {
            return authenticationService.getUserForGoogleLogin(oauth2User);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private boolean canPromote(User actor, Authentication authentication) {
        if (actor == null
                || actor.getAccountStatus() != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(actor.getActive())) {
            return false;
        }

        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            return superAdminAuthorizationService.isSuperAdmin(authentication)
                    && adminAccessService.hasActiveAdminAccess(actor);
        }

        return actor.getRole() == UserRole.ADMIN
                && adminAccessService.hasActiveAdminAccess(actor);
    }
}
