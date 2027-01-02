package com.cricklocal.controller;

import com.cricklocal.dto.PublicRosterAccessResponse;
import com.cricklocal.dto.PublicWorkspaceRosterResponse;
import com.cricklocal.service.WorkspacePublicRosterAccessService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class PublicWorkspaceRosterController {

    private final WorkspacePublicRosterAccessService rosterAccessService;

    public PublicWorkspaceRosterController(
            WorkspacePublicRosterAccessService rosterAccessService) {
        this.rosterAccessService = rosterAccessService;
    }

    @GetMapping("/api/teams/public-roster-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public PublicRosterAccessResponse getPublicRosterAccess(
            Authentication authentication) {
        return rosterAccessService.getCurrentAccess(authentication);
    }

    @PostMapping("/api/teams/public-roster-access")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public PublicRosterAccessResponse generatePublicRosterAccess(
            Authentication authentication) {
        return rosterAccessService.generateCurrentAccess(authentication);
    }

    @DeleteMapping("/api/teams/public-roster-access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public void revokePublicRosterAccess(Authentication authentication) {
        rosterAccessService.revokeCurrentAccess(authentication);
    }

    @GetMapping("/api/public/teams/{token}")
    public PublicWorkspaceRosterResponse getPublicWorkspaceRoster(
            @PathVariable String token) {
        return rosterAccessService.getPublicRoster(token);
    }
}
