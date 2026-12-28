package com.cricklocal.controller;

import com.cricklocal.dto.FinalizePlayerAwardRequest;
import com.cricklocal.dto.PlayerAwardCandidateResponse;
import com.cricklocal.dto.PlayerAwardResponse;
import com.cricklocal.service.PlayerAwardService;
import com.cricklocal.service.PlayerDataScopeService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/awards")
public class PlayerAwardController {

    private final PlayerAwardService playerAwardService;
    private final PlayerDataScopeService playerDataScopeService;

    public PlayerAwardController(
            PlayerAwardService playerAwardService,
            PlayerDataScopeService playerDataScopeService) {
        this.playerAwardService = playerAwardService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/matches/{matchId}/man-of-match/candidates")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public List<PlayerAwardCandidateResponse> getManOfTheMatchCandidates(
            @PathVariable Long matchId,
            Authentication authentication) {
        return playerAwardService.getMatchCandidates(matchId);
    }

    @PutMapping("/matches/{matchId}/man-of-match")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public PlayerAwardResponse finalizeManOfTheMatch(
            @PathVariable Long matchId,
            @Valid @RequestBody FinalizePlayerAwardRequest request,
            Authentication authentication) {
        return playerAwardService.finalizeManOfTheMatch(
                matchId, request, authentication);
    }

    @GetMapping("/series/{seriesId}/man-of-series/candidates")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public List<PlayerAwardCandidateResponse> getManOfTheSeriesCandidates(
            @PathVariable Long seriesId,
            Authentication authentication) {
        return playerAwardService.getSeriesCandidates(
                seriesId,
                getAccessibleMatchIds(authentication));
    }

    @PutMapping("/series/{seriesId}/man-of-series")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public PlayerAwardResponse finalizeManOfTheSeries(
            @PathVariable Long seriesId,
            @Valid @RequestBody FinalizePlayerAwardRequest request,
            Authentication authentication) {
        return playerAwardService.finalizeManOfTheSeries(
                seriesId,
                request,
                authentication,
                getAccessibleMatchIds(authentication));
    }

    private java.util.Set<Long> getAccessibleMatchIds(Authentication authentication) {
        return playerDataScopeService.isWorkspaceScopedUser(authentication)
                ? playerDataScopeService.getAccessibleMatchIds(authentication)
                : null;
    }
}
