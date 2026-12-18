package com.cricklocal.controller;

import com.cricklocal.dto.ScorecardResponse;
import com.cricklocal.service.ScorecardService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/matches")
public class ScorecardController {

    private final ScorecardService scorecardService;
    private final PlayerDataScopeService playerDataScopeService;

    public ScorecardController(
            ScorecardService scorecardService,
            PlayerDataScopeService playerDataScopeService) {
        this.scorecardService = scorecardService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/{matchId}/scorecard")
    @PreAuthorize(
        "@permissionAuthorizationService.isAllowed(authentication, 'SCORECARDS', T(com.cricklocal.entity.PermissionAction).VIEW)"
        + " or @publicScoreDisplayAuthorizationService.canAccessMatch(#p0, #p1)"
    )
    public ScorecardResponse getScorecard(
            @PathVariable Long matchId,
            @RequestHeader(
                    name = "X-Public-Display-Token",
                    required = false
            ) String displayToken,
            Authentication authentication) {

        playerDataScopeService.requireMatchAccess(matchId, authentication);
        return scorecardService.getScorecard(matchId);
    }
}