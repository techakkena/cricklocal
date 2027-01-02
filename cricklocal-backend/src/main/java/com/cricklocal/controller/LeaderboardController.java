package com.cricklocal.controller;

import com.cricklocal.dto.LeaderboardEntryResponse;
import com.cricklocal.dto.LeaderboardDetailsResponse;
import com.cricklocal.dto.LeaderboardResponse;
import com.cricklocal.service.LeaderboardService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/leaderboards")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;
    private final PlayerDataScopeService playerDataScopeService;

    public LeaderboardController(
            LeaderboardService leaderboardService,
            PlayerDataScopeService playerDataScopeService) {
        this.leaderboardService = leaderboardService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/top-runs")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LEADERBOARDS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public LeaderboardResponse getTopRunScorers(Authentication authentication) {
        return scope(leaderboardService.getTopRunScorers(), authentication);
    }

    @GetMapping("/top-wickets")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LEADERBOARDS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public LeaderboardResponse getTopWicketTakers(Authentication authentication) {
        return scope(leaderboardService.getTopWicketTakers(), authentication);
    }

    @GetMapping("/top-fielding")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LEADERBOARDS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public LeaderboardResponse getTopFieldingPlayers(Authentication authentication) {
        return scope(leaderboardService.getTopFieldingPlayers(), authentication);
    }


    @GetMapping("/details")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LEADERBOARDS', T(com.cricklocal.entity.PermissionAction).VIEW) and (#seriesId == null or (@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)))")
    public LeaderboardDetailsResponse getDetailedStatistics(
            @RequestParam(required = false) Long seriesId,
            Authentication authentication) {
        LeaderboardDetailsResponse response =
                leaderboardService.getDetailedStatistics(seriesId);
        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return response;
        }

        Set<Long> accessiblePlayerIds =
                playerDataScopeService.getAccessiblePlayerIds(authentication);
        return new LeaderboardDetailsResponse(response.entries().stream()
                .filter(entry -> accessiblePlayerIds.contains(entry.playerId()))
                .toList());
    }

    private LeaderboardResponse scope(
            LeaderboardResponse response,
            Authentication authentication) {
        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return response;
        }

        Set<Long> accessiblePlayerIds =
                playerDataScopeService.getAccessiblePlayerIds(authentication);
        AtomicLong rank = new AtomicLong(1L);

        response.setEntries(response.getEntries().stream()
                .filter(entry -> accessiblePlayerIds.contains(entry.getPlayerId()))
                .map(entry -> {
                    entry.setRank(rank.getAndIncrement());
                    return entry;
                })
                .toList());

        return response;
    }
}
