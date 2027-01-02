package com.cricklocal.controller;

import com.cricklocal.dto.LivePlayerDistributionAccessResponse;
import com.cricklocal.dto.LivePlayerDistributionSnapshotRequest;
import com.cricklocal.dto.PublicLivePlayerDistributionResponse;
import com.cricklocal.service.LivePlayerDistributionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
public class LivePlayerDistributionController {

    private final LivePlayerDistributionService distributionService;

    public LivePlayerDistributionController(
            LivePlayerDistributionService distributionService) {
        this.distributionService = distributionService;
    }

    @GetMapping("/api/player-distributions/live-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public LivePlayerDistributionAccessResponse getAccess(
            Authentication authentication) {
        return distributionService.getCurrentAccess(authentication);
    }

    @PostMapping("/api/player-distributions/live-access")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public LivePlayerDistributionAccessResponse startLiveLink(
            Authentication authentication,
            @Valid @RequestBody LivePlayerDistributionSnapshotRequest snapshot) {
        return distributionService.startLiveLink(authentication, snapshot);
    }

    @PutMapping("/api/player-distributions/live-access/{token}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public LivePlayerDistributionAccessResponse updateSnapshot(
            Authentication authentication,
            @PathVariable String token,
            @Valid @RequestBody LivePlayerDistributionSnapshotRequest snapshot) {
        return distributionService.updateLiveSnapshot(
                authentication, token, snapshot);
    }

    @DeleteMapping("/api/player-distributions/live-access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public void revokeLiveLink(Authentication authentication) {
        distributionService.revokeLiveLink(authentication);
    }

    @GetMapping("/api/public/player-distributions/{token}")
    public PublicLivePlayerDistributionResponse getPublicSnapshot(
            @PathVariable String token) {
        return distributionService.getPublicSnapshot(token);
    }
}
