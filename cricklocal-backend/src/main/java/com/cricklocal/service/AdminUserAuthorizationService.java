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
        return superAdminAuthorizationService.isSuperAdmin(authentication);
    }
}
