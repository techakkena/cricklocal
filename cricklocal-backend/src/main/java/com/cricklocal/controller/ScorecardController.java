package com.cricklocal.controller;

import com.cricklocal.dto.ScorecardResponse;
import com.cricklocal.service.ScorecardService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.PublicScoreDisplayAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/matches")
public class ScorecardController {

    private final ScorecardService scorecardService;
    private final PlayerDataScopeService playerDataScopeService;
    private final PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService;

    public ScorecardController(
            ScorecardService scorecardService,
            PlayerDataScopeService playerDataScopeService,
            PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService) {
        this.scorecardService = scorecardService;
        this.playerDataScopeService = playerDataScopeService;
        this.publicScoreDisplayAuthorizationService = publicScoreDisplayAuthorizationService;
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

        boolean validPublicToken =
                publicScoreDisplayAuthorizationService.canAccessMatch(
                        matchId,
                        displayToken
                );

        if (!validPublicToken) {
            playerDataScopeService.requireMatchAccess(matchId, authentication);
        }

        return scorecardService.getScorecard(matchId);
    }
}