package com.cricklocal.controller;

import com.cricklocal.dto.MatchResultResponse;
import com.cricklocal.service.MatchResultService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/matches")
public class MatchResultController {

    private final MatchResultService matchResultService;
    private final ScoreOperatorAuthorizationService operatorAuthorizationService;
    private final PlayerDataScopeService playerDataScopeService;

    public MatchResultController(
            MatchResultService matchResultService,
            ScoreOperatorAuthorizationService operatorAuthorizationService,
            PlayerDataScopeService playerDataScopeService) {

        this.matchResultService = matchResultService;
        this.operatorAuthorizationService = operatorAuthorizationService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @PostMapping("/{matchId}/complete")
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessMatch(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication))")
    public MatchResultResponse completeMatch(
            @PathVariable Long matchId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false) String sessionToken) {

        operatorAuthorizationService.requireSessionForMatchIfProvided(
                sessionToken,
                matchId
        );

        return matchResultService.completeMatch(matchId);
    }

    /**
     * Legacy endpoint intentionally disabled.
     *
     * Result confirmation must use /complete,
     * which validates the score operator session.
     */
    @PostMapping("/{matchId}/result")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public MatchResultResponse recordResult(
            @PathVariable Long matchId) {

        throw new ResponseStatusException(
                HttpStatus.GONE,
                "Use POST /api/matches/{matchId}/complete to finalize a match"
        );
    }

    @GetMapping("/{matchId}/result")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public MatchResultResponse getResult(
            @PathVariable Long matchId,
            Authentication authentication) {
        playerDataScopeService.requireMatchAccess(matchId, authentication);
        return matchResultService.getResult(matchId);
    }
}