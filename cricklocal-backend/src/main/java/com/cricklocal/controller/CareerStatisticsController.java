package com.cricklocal.controller;

import com.cricklocal.dto.CareerStatsResponse;
import com.cricklocal.service.CareerStatisticsService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/players")
public class CareerStatisticsController {

    private final CareerStatisticsService careerStatisticsService;
    private final PlayerDataScopeService playerDataScopeService;

    public CareerStatisticsController(
            CareerStatisticsService careerStatisticsService,
            PlayerDataScopeService playerDataScopeService) {

        this.careerStatisticsService = careerStatisticsService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/{playerId}/career-stats")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'STATISTICS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public CareerStatsResponse getCareerStats(
            @PathVariable Long playerId,
            Authentication authentication) {

        playerDataScopeService.requirePlayerAccess(playerId, authentication);
        return careerStatisticsService.getCareerStats(playerId);
    }
}