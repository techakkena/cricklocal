package com.cricklocal.controller;

import com.cricklocal.dto.ScorecardResponse;
import com.cricklocal.service.ScorecardService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.PublicScoreDisplayAuthorizationService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/matches")
public class ScorecardController {

    private final ScorecardService scorecardService;
    private final PlayerDataScopeService playerDataScopeService;
    private final PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService;
    private final ScoreOperatorAuthorizationService scoreOperatorAuthorizationService;

    public ScorecardController(
            ScorecardService scorecardService,
            PlayerDataScopeService playerDataScopeService,
            PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService,
            ScoreOperatorAuthorizationService scoreOperatorAuthorizationService) {
        this.scorecardService = scorecardService;
        this.playerDataScopeService = playerDataScopeService;
        this.publicScoreDisplayAuthorizationService = publicScoreDisplayAuthorizationService;
        this.scoreOperatorAuthorizationService = scoreOperatorAuthorizationService;
    }

    @GetMapping("/{matchId}/scorecard")
    @PreAuthorize(
        "@permissionAuthorizationService.isAllowed(authentication, 'SCORECARDS', T(com.cricklocal.entity.PermissionAction).VIEW)"
        + " or @publicScoreDisplayAuthorizationService.canAccessMatch(#p0, #p1)"
        + " or @scoreOperatorAuthorizationService.canAccessMatch(#p0, #p2)"
    )
    public ScorecardResponse getScorecard(
            @PathVariable Long matchId,
            @RequestHeader(
                    name = "X-Public-Display-Token",
                    required = false
            ) String displayToken,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            ) String operatorSessionToken,
            Authentication authentication) {

        boolean validPublicToken =
                publicScoreDisplayAuthorizationService.canAccessMatch(matchId, displayToken);
        boolean validOperatorSession =
                scoreOperatorAuthorizationService.canAccessMatch(matchId, operatorSessionToken);

        if (!validPublicToken && !validOperatorSession) {
            playerDataScopeService.requireMatchAccess(matchId, authentication);
        }

        return scorecardService.getScorecard(matchId);
    }
}