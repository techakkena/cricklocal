package com.cricklocal.controller;

import com.cricklocal.dto.PlayerPortalResponse;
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

    public PlayerPortalController(
            PlayerPortalService playerPortalService,
            PlayerDataScopeService playerDataScopeService) {
        this.playerPortalService = playerPortalService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @GetMapping("/me")
    public PlayerPortalResponse getMyCricket(Authentication authentication) {
        if (!playerDataScopeService.isPlayer(authentication)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "PLAYER role is required");
        }

        return playerPortalService.getMyCricket(authentication);
    }
}
