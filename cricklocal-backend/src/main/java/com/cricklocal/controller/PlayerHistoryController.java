package com.cricklocal.controller;

import com.cricklocal.dto.PlayerMatchHistoryResponse;
import com.cricklocal.service.PlayerHistoryService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/players")
public class PlayerHistoryController {

    private final PlayerHistoryService playerHistoryService;
    private final PlayerDataScopeService playerDataScopeService;

    public PlayerHistoryController(
            PlayerHistoryService playerHistoryService,
            PlayerDataScopeService playerDataScopeService) {

        this.playerHistoryService = playerHistoryService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/{playerId}/history")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'HISTORY', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<PlayerMatchHistoryResponse> getPlayerMatchHistory(
            @PathVariable Long playerId,
            Authentication authentication) {

        playerDataScopeService.requirePlayerHistoryAccess(playerId, authentication);
        return playerHistoryService.getPlayerMatchHistory(playerId);
    }
}