package com.cricklocal.controller;

import com.cricklocal.dto.UserPermissionResponse;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.service.PermissionService;
import com.cricklocal.service.AdminAccessService;
import com.cricklocal.service.AuthenticationService;
import com.cricklocal.service.SuperAdminAuthorizationService;
import com.cricklocal.repository.PlayerRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthenticationService authenticationService;
    private final PlayerRepository playerRepository;
    private final AdminAccessService adminAccessService;
    private final SuperAdminAuthorizationService superAdminAuthorizationService;
    private final PermissionService permissionService;

    public AuthController(
            AuthenticationService authenticationService,
            PlayerRepository playerRepository,
            AdminAccessService adminAccessService,
            SuperAdminAuthorizationService superAdminAuthorizationService,
            PermissionService permissionService
    ) {
        this.authenticationService = authenticationService;
        this.playerRepository = playerRepository;
        this.adminAccessService = adminAccessService;
        this.superAdminAuthorizationService = superAdminAuthorizationService;
        this.permissionService = permissionService;
    }

    @GetMapping("/api/auth/me")
    public ResponseEntity<AuthUserResponse> currentUser(
            Authentication authentication
    ) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return ResponseEntity.status(401).build();
        }

        User user = authenticationService.getUserForGoogleLogin(oauth2User);

        Player player = playerRepository.findByUser(user).orElse(null);

        boolean hasPlayerProfile = player != null;

        boolean hasActiveAdminAccess =
                adminAccessService.hasActiveAdminAccess(user);

        boolean isSuperAdmin =
                superAdminAuthorizationService.isSuperAdmin(authentication);

        PlayerProfileResponse playerProfile =
                new PlayerProfileResponse(
                        hasPlayerProfile,
                        hasPlayerProfile ? player.getId() : null,
                        hasPlayerProfile
                                && player.getRegistrationStatus() != null
                                ? player.getRegistrationStatus().name()
                                : null
                );

        AdminAccessResponse adminAccess =
                new AdminAccessResponse(
                        hasActiveAdminAccess,
                        isSuperAdmin
                );

        return ResponseEntity.ok(
                new AuthUserResponse(
                        user.getId(),
                        user.getEmail(),
                        user.getDisplayName(),
                        user.getRole().name(),
                        user.getActive(),
                        playerProfile,
                        adminAccess
                )
        );
    }

    public record AuthUserResponse(
            Long id,
            String email,
            String displayName,
            String role,
            Boolean active,
            PlayerProfileResponse playerProfile,
            AdminAccessResponse adminAccess
    ) {}

    public record PlayerProfileResponse(
            Boolean exists,
            Long playerId,
            String registrationStatus
    ) {}

    public record AdminAccessResponse(
            Boolean active,
            Boolean superAdmin
    ) {}

    
    @GetMapping("/api/auth/permissions")
    public ResponseEntity<UserPermissionResponse> currentUserPermissions(
                Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
                return ResponseEntity.status(401).build();
        }

        User user = authenticationService.getUserForGoogleLogin(oauth2User);

        if (user == null) {
                return ResponseEntity.status(401).build();
        }

        if (user.getAccountStatus() != UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
                return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(
                permissionService.getEffectivePermissions(user)
        );
    }
}