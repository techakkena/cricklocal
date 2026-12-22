package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service("adminUserAuthorizationService")
public class AdminUserAuthorizationService {

    private final AuthenticationService authenticationService;
    private final AdminAccessService adminAccessService;

    public AdminUserAuthorizationService(
            AuthenticationService authenticationService,
            AdminAccessService adminAccessService
    ) {
        this.authenticationService = authenticationService;
        this.adminAccessService = adminAccessService;
    }

    public boolean canPromotePlayers(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        if (!isActive(actor)) {
            return false;
        }

        // SUPER_ADMIN is authorized by the active database role. It must not
        // depend on a separate Admin entitlement or an email allow-list.
        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }

        return actor.getRole() == UserRole.ADMIN
                && adminAccessService.hasActiveAdminAccess(actor);
    }

    public boolean canManageRoles(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        return isActive(actor) && actor.getRole() == UserRole.SUPER_ADMIN;
    }

    public User requirePromotionActor(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        if (!canPromote(actor, authentication)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only an active Admin or Super Admin can promote players to Admin");
        }
        return actor;
    }

    private boolean canPromote(User actor, Authentication authentication) {
        if (!isActive(actor)) {
            return false;
        }

        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }

        return actor.getRole() == UserRole.ADMIN
                && adminAccessService.hasActiveAdminAccess(actor);
    }

    private boolean isActive(User user) {
        return user != null
                && user.getAccountStatus() == UserAccountStatus.ACTIVE
                && Boolean.TRUE.equals(user.getActive());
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
}
