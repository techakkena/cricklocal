package com.cricklocal.controller;

import com.cricklocal.dto.AbandonMatchRequest;
import com.cricklocal.dto.CreateMatchRequest;
import com.cricklocal.dto.MatchResponse;
import com.cricklocal.entity.Match;
import com.cricklocal.service.MatchService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.PublicScoreDisplayAuthorizationService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.cricklocal.entity.PermissionAction;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final PlayerDataScopeService playerDataScopeService;
    private final PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService;
    private final ScoreOperatorAuthorizationService scoreOperatorAuthorizationService;

    public MatchController(
            MatchService matchService,
            PlayerDataScopeService playerDataScopeService,
            PublicScoreDisplayAuthorizationService publicScoreDisplayAuthorizationService,
            ScoreOperatorAuthorizationService scoreOperatorAuthorizationService) {
        this.matchService = matchService;
        this.playerDataScopeService = playerDataScopeService;
        this.publicScoreDisplayAuthorizationService = publicScoreDisplayAuthorizationService;
        this.scoreOperatorAuthorizationService = scoreOperatorAuthorizationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).CREATE) and @playerDataScopeService.canAccessTeam(#request.teamAId, authentication) and @playerDataScopeService.canAccessTeam(#request.teamBId, authentication) and (#request.seriesId == null or @playerDataScopeService.canAccessSeries(#request.seriesId, authentication))")
    public MatchResponse createMatch(
            @Valid @RequestBody CreateMatchRequest request) {

        Match match = matchService.createMatch(request);

        return matchService.getMatchById(match.getId());
    }

   @PutMapping("/{matchId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication) and @playerDataScopeService.canAccessTeam(#request.teamAId, authentication) and @playerDataScopeService.canAccessTeam(#request.teamBId, authentication) and (#request.seriesId == null or @playerDataScopeService.canAccessSeries(#request.seriesId, authentication))")
    public MatchResponse updateMatch(
            @PathVariable Long matchId,
            @Valid @RequestBody CreateMatchRequest request) {

        return matchService.updateMatch(matchId, request);
    }

    @PostMapping("/{matchId}/abandon")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public MatchResponse abandonMatch(
            @PathVariable Long matchId,
            @Valid @RequestBody AbandonMatchRequest request) {

        return matchService.abandonMatch(
                matchId,
                request.getReason()
        );
    }

    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<MatchResponse> getAllMatches(Authentication authentication) {
        List<MatchResponse> allMatches = matchService.getAllMatches();

        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return allMatches;
        }

        java.util.Set<Long> accessibleMatchIds =
                playerDataScopeService.getAccessibleMatchIds(authentication);

        return allMatches.stream()
                .filter(match -> accessibleMatchIds.contains(match.getId()))
                .toList();
    }

    @GetMapping("/history")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'HISTORY', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<MatchResponse> getMatchHistory(Authentication authentication) {
        List<MatchResponse> matchHistory = matchService.getMatchHistory();

        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return matchHistory;
        }

        java.util.Set<Long> accessibleMatchIds =
                playerDataScopeService.getAccessibleMatchIds(authentication);

        return matchHistory.stream()
                .filter(match -> accessibleMatchIds.contains(match.getId()))
                .toList();
    }

    @GetMapping("/{matchId}")
    @PreAuthorize(
        "@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).VIEW)"
        + " or @publicScoreDisplayAuthorizationService.canAccessMatch(#p0, #p1)"
        + " or @scoreOperatorAuthorizationService.canAccessMatch(#p0, #p2)"
    )
    public MatchResponse getMatchById(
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

        return matchService.getMatchById(matchId);
    }

    @DeleteMapping("/{matchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'MATCHES', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessMatch(#matchId, authentication)")
    public void deleteMatch(@PathVariable Long matchId) {

        matchService.deleteMatch(matchId);
    }
}