package com.cricklocal.controller;

import com.cricklocal.dto.PlayerPortalResponse;
import com.cricklocal.dto.PlayerPerformanceSummaryResponse;
import com.cricklocal.service.PermissionAuthorizationService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.PlayerPortalService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/player-portal")
public class PlayerPortalController {

    private final PlayerPortalService playerPortalService;
    private final PlayerDataScopeService playerDataScopeService;
    private final PermissionAuthorizationService permissionAuthorizationService;

    public PlayerPortalController(
            PlayerPortalService playerPortalService,
            PlayerDataScopeService playerDataScopeService,
            PermissionAuthorizationService permissionAuthorizationService) {
        this.playerPortalService = playerPortalService;
        this.playerDataScopeService = playerDataScopeService;
        this.permissionAuthorizationService = permissionAuthorizationService;
    }

    @GetMapping("/me")
    public PlayerPortalResponse getMyCricket(Authentication authentication) {
        if (!playerDataScopeService.isPlayer(authentication)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "PLAYER role is required");
        }

        if (!permissionAuthorizationService.isAllowed(
                authentication,
                "DASHBOARD",
                com.cricklocal.entity.PermissionAction.VIEW)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Player dashboard access is disabled for this account");
        }

        PlayerPortalResponse response =
                playerPortalService.getMyCricket(authentication);

        boolean canViewTeams = permissionAuthorizationService.isAllowed(
                authentication,
                "TEAMS",
                com.cricklocal.entity.PermissionAction.VIEW);
        boolean canViewMatches = permissionAuthorizationService.isAllowed(
                authentication,
                "MATCHES",
                com.cricklocal.entity.PermissionAction.VIEW);
        boolean canViewSeries = permissionAuthorizationService.isAllowed(
                authentication,
                "SERIES",
                com.cricklocal.entity.PermissionAction.VIEW);
        boolean canViewPerformance = permissionAuthorizationService.isAllowed(
                authentication,
                "HISTORY",
                com.cricklocal.entity.PermissionAction.VIEW);

        PlayerPerformanceSummaryResponse performance =
                canViewPerformance
                        ? response.performance()
                        : new PlayerPerformanceSummaryResponse(
                                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        return new PlayerPortalResponse(
                response.profile(),
                canViewTeams ? response.teams() : java.util.List.of(),
                canViewMatches ? response.matches() : java.util.List.of(),
                canViewSeries ? response.series() : java.util.List.of(),
                performance,
                canViewPerformance
                        ? response.recentPerformances()
                        : java.util.List.of()
        );
    }
}
