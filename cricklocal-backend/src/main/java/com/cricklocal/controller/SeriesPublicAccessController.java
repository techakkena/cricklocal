package com.cricklocal.controller;

import com.cricklocal.dto.SeriesDetailsResponse;
import com.cricklocal.dto.SeriesPublicAccessResponse;
import com.cricklocal.entity.Series;
import com.cricklocal.service.SeriesPublicAccessService;
import com.cricklocal.service.SeriesFixtureService;
import com.cricklocal.service.SeriesService;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/series")
public class SeriesPublicAccessController {

    private final SeriesPublicAccessService accessService;
    private final SeriesService seriesService;
    private final SeriesFixtureService seriesFixtureService;

    public SeriesPublicAccessController(
            SeriesPublicAccessService accessService,
            SeriesService seriesService,
            SeriesFixtureService seriesFixtureService) {
        this.accessService = accessService;
        this.seriesService = seriesService;
        this.seriesFixtureService = seriesFixtureService;
    }

    @GetMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public SeriesPublicAccessResponse getActiveAccess(
            @PathVariable Long seriesId) {
        return accessService.getActiveAccess(seriesId);
    }

    @PostMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT)")
    @ResponseStatus(HttpStatus.CREATED)
    public SeriesPublicAccessResponse generateAccess(
            @PathVariable Long seriesId) {
        return accessService.generateAccess(seriesId);
    }

    @DeleteMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeAccess(@PathVariable Long seriesId) {
        accessService.revokeAccess(seriesId);
    }

    @GetMapping("/public/{token}")
    public SeriesDetailsResponse getPublicSeries(
            @PathVariable String token) {

        Series series = accessService.validateAccess(token);

        SeriesDetailsResponse response =
                seriesService.getSeriesDetails(series.getId());

        response.setFixtures(
                seriesFixtureService.getFixtures(series.getId()));

        return response;
    }
}