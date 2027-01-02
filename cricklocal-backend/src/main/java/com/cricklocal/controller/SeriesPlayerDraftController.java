package com.cricklocal.controller;

import com.cricklocal.dto.ConfigureSeriesPlayerDraftRequest;
import com.cricklocal.dto.CreateSeriesPlayerDraftPickRequest;
import com.cricklocal.dto.SeriesPlayerDraftResponse;
import com.cricklocal.service.SeriesPlayerDraftService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/series/{seriesId}/player-draft")
public class SeriesPlayerDraftController {

    private final SeriesPlayerDraftService playerDraftService;

    public SeriesPlayerDraftController(SeriesPlayerDraftService playerDraftService) {
        this.playerDraftService = playerDraftService;
    }

    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPlayerDraftResponse getDraft(
            @PathVariable Long seriesId,
            Authentication authentication) {
        return playerDraftService.getDraft(seriesId, authentication);
    }

    @PutMapping
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPlayerDraftResponse configure(
            @PathVariable Long seriesId,
            @Valid @RequestBody ConfigureSeriesPlayerDraftRequest request,
            Authentication authentication) {
        return playerDraftService.configure(seriesId, request, authentication);
    }

    @PostMapping("/picks")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPlayerDraftResponse addPick(
            @PathVariable Long seriesId,
            @Valid @RequestBody CreateSeriesPlayerDraftPickRequest request,
            Authentication authentication) {
        return playerDraftService.addPick(seriesId, request, authentication);
    }

    @DeleteMapping("/picks/last")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPlayerDraftResponse undoLastPick(
            @PathVariable Long seriesId,
            Authentication authentication) {
        return playerDraftService.undoLastPick(seriesId, authentication);
    }

    @PostMapping("/finalize")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPlayerDraftResponse finalizeDraft(
            @PathVariable Long seriesId,
            Authentication authentication) {
        return playerDraftService.finalizeDraft(seriesId, authentication);
    }
}
