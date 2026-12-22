package com.cricklocal.controller;

import com.cricklocal.dto.RecordTossRequest;
import com.cricklocal.dto.TossResponse;
import com.cricklocal.service.TossService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches")
public class TossController {

    private final TossService tossService;
    private final PlayerDataScopeService playerDataScopeService;

    public TossController(
            TossService tossService,
            PlayerDataScopeService playerDataScopeService) {
        this.tossService = tossService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @PostMapping("/{matchId}/toss")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCH_PREPARATION', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public TossResponse recordToss(
            @PathVariable Long matchId,
            @Valid @RequestBody RecordTossRequest request) {

        return tossService.recordToss(
                matchId,
                request
        );
    }

    @GetMapping("/{matchId}/toss")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCH_PREPARATION', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public TossResponse getToss(
            @PathVariable Long matchId,
            Authentication authentication) {
        playerDataScopeService.requireMatchAccess(matchId, authentication);
        return tossService.getTossByMatchId(matchId);
    }
}