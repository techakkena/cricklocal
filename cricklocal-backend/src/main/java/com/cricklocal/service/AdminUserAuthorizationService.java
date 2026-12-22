package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service("adminUserAuthorizationService")
public class AdminUserAuthorizationService {

    private final AuthenticationService authenticationService;

    public AdminUserAuthorizationService(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    /**
     * Only an active SUPER_ADMIN may view eligible players for promotion or
     * invoke the PLAYER-to-ADMIN promotion endpoint.
     */
    public boolean canPromotePlayers(Authentication authentication) {
        return canManageRoles(authentication);
    }

    public boolean canManageRoles(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        return isActive(actor) && actor.getRole() == UserRole.SUPER_ADMIN;
    }

    public User requirePromotionActor(Authentication authentication) {
        User actor = authenticatedUser(authentication);
        if (!isActive(actor) || actor.getRole() != UserRole.SUPER_ADMIN) {
            throw new AccessDeniedException(
                    "Only an active Super Admin can promote players to Admin");
        }
        return actor;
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
