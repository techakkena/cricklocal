package com.cricklocal.controller;

import com.cricklocal.entity.Player;
import com.cricklocal.service.PermissionAuthorizationService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.PlayerPhotoService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

@RestController
public class PlayerPhotoController {

    private final PlayerPhotoService playerPhotoService;
    private final PlayerDataScopeService playerDataScopeService;
    private final PermissionAuthorizationService permissionAuthorizationService;

    public PlayerPhotoController(
            PlayerPhotoService playerPhotoService,
            PlayerDataScopeService playerDataScopeService,
            PermissionAuthorizationService permissionAuthorizationService) {
        this.playerPhotoService = playerPhotoService;
        this.playerDataScopeService = playerDataScopeService;
        this.permissionAuthorizationService = permissionAuthorizationService;
    }

    @PostMapping("/api/players/{playerId}/photo")
    public ResponseEntity<Void> uploadPlayerPhoto(
            @PathVariable Long playerId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        boolean managerCanEdit = permissionAuthorizationService.isAllowed(
                authentication,
                "PLAYERS",
                com.cricklocal.entity.PermissionAction.EDIT
        ) && playerDataScopeService.canAccessPlayer(playerId, authentication);

        boolean playerOwnsProfile = false;
        if (!managerCanEdit) {
            try {
                Player currentPlayer = playerDataScopeService.requireCurrentPlayer(authentication);
                playerOwnsProfile = currentPlayer.getId().equals(playerId);
            } catch (AccessDeniedException ignored) {
                // The upload is denied below unless the caller is an authorised manager.
            }
        }

        if (!managerCanEdit && !playerOwnsProfile) {
            throw new AccessDeniedException("You may only upload a photo for your own player profile.");
        }

        playerPhotoService.upload(playerId, file);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/public/players/{playerId}/photo")
    public ResponseEntity<byte[]> getPublicPlayerPhoto(@PathVariable Long playerId) {
        return playerPhotoService.getPhoto(playerId)
                .map(photo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(photo.contentType()))
                        .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                        .body(photo.imageData()))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}
