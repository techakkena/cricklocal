package com.cricklocal.controller;

import com.cricklocal.dto.AdminUserCandidateResponse;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.dto.WithdrawAdminRequest;
import com.cricklocal.service.AuthenticationService;
import com.cricklocal.service.AdminUserAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import com.cricklocal.service.AdminUserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final AuthenticationService authenticationService;
    private final AdminUserAuthorizationService adminUserAuthorizationService;

    public AdminUserController(
            AdminUserService adminUserService,
            AuthenticationService authenticationService,
            AdminUserAuthorizationService adminUserAuthorizationService) {
        this.adminUserService = adminUserService;
        this.authenticationService = authenticationService;
        this.adminUserAuthorizationService = adminUserAuthorizationService;
    }

    @GetMapping
    @PreAuthorize("@adminUserAuthorizationService.canManageRoles(authentication)")
    public ResponseEntity<List<User>> getUsers() {
        return ResponseEntity.ok(adminUserService.getUsers());
    }

    @GetMapping("/eligible-players")
    @PreAuthorize("@adminUserAuthorizationService.canPromotePlayers(authentication)")
    public ResponseEntity<List<AdminUserCandidateResponse>> getEligiblePlayersForAdminPromotion() {
        return ResponseEntity.ok(
                adminUserService.getEligiblePlayersForAdminPromotion()
        );
    }

    @GetMapping("/admins")
    @PreAuthorize("@adminUserAuthorizationService.canManageRoles(authentication)")
    public ResponseEntity<List<AdminUserCandidateResponse>> getAdministrators() {
        return ResponseEntity.ok(adminUserService.getAdministrators());
    }

    @PostMapping("/{userId}/block")
    @PreAuthorize("@adminUserAuthorizationService.canManageRoles(authentication)")
    public ResponseEntity<User> blockUser(
            @PathVariable Long userId) {

        return ResponseEntity.ok(
                adminUserService.blockUser(userId)
        );
    }

    @PostMapping("/{userId}/activate")
    @PreAuthorize("@adminUserAuthorizationService.canManageRoles(authentication)")
    public ResponseEntity<User> activateUser(
            @PathVariable Long userId) {

        return ResponseEntity.ok(
                adminUserService.activateUser(userId)
        );
    }

    @PostMapping("/{userId}/approve-admin")
    @PreAuthorize("@adminUserAuthorizationService.canPromotePlayers(authentication)")
    public ResponseEntity<User> approveAdmin(
            @PathVariable Long userId,
            Authentication authentication) {

        return ResponseEntity.ok(
                adminUserService.approveAdmin(
                        userId,
                        adminUserAuthorizationService.requirePromotionActor(authentication)
                )
        );
    }

    @PostMapping("/{userId}/withdraw-admin")
    @PreAuthorize("@adminUserAuthorizationService.canManageRoles(authentication)")
    public ResponseEntity<User> withdrawAdmin(
            @PathVariable Long userId,
            @RequestBody WithdrawAdminRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                adminUserService.withdrawAdmin(
                        userId,
                        request.targetRole(),
                        currentUser(authentication)
                )
        );
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            throw new IllegalStateException("Authenticated Super Admin could not be resolved");
        }
        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        if (user == null || user.getRole() != UserRole.SUPER_ADMIN) {
            throw new IllegalStateException("Only Super Admin can change user roles");
        }
        return user;
    }
}
