package com.cricklocal.controller;

import com.cricklocal.dto.AddPlayerToSeriesRequest;
import com.cricklocal.dto.AddTeamToSeriesRequest;
import com.cricklocal.dto.CreateSeriesRequest;
import com.cricklocal.dto.SeriesDetailsResponse;
import com.cricklocal.dto.SeriesParticipationResponse;
import com.cricklocal.dto.SeriesResponse;
import com.cricklocal.dto.UpdateSeriesRequest;
import com.cricklocal.dto.UpdateSeriesDrawRequest;
import com.cricklocal.dto.SeriesStageResponse;
import com.cricklocal.dto.TeamEntryStageResponse;
import com.cricklocal.dto.UpdateSeriesStagesRequest;
import com.cricklocal.dto.UpdateTeamEntryStageRequest;
import com.cricklocal.dto.CreateSeriesFixtureRequest;
import com.cricklocal.dto.SeriesFixtureResponse;
import com.cricklocal.dto.ConfirmFixtureDrawSelectionRequest;
import com.cricklocal.dto.UpdateSeriesFixtureScheduleRequest;
import com.cricklocal.service.SeriesFixtureService;
import com.cricklocal.service.SeriesParticipationService;
import com.cricklocal.service.SeriesService;
import com.cricklocal.service.SeriesStageService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/series")
public class SeriesController {

    private final SeriesService seriesService;
    private final SeriesParticipationService seriesParticipationService;
    private final SeriesStageService seriesStageService;
    private final SeriesFixtureService seriesFixtureService;
    private final PlayerDataScopeService playerDataScopeService;

    public SeriesController(
            SeriesService seriesService,
            SeriesParticipationService seriesParticipationService,
            SeriesStageService seriesStageService,
            SeriesFixtureService seriesFixtureService,
            PlayerDataScopeService playerDataScopeService) {

        this.seriesService = seriesService;
        this.seriesParticipationService = seriesParticipationService;
        this.seriesStageService = seriesStageService;
        this.seriesFixtureService = seriesFixtureService;
        this.playerDataScopeService = playerDataScopeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).CREATE)")
    public SeriesResponse createSeries(
            @Valid @RequestBody CreateSeriesRequest request) {

        return seriesService.createSeries(request);
    }

    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<SeriesResponse> getAllSeries(Authentication authentication) {
        List<SeriesResponse> allSeries = seriesService.getAllSeries();

        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return allSeries;
        }

        java.util.Set<Long> accessibleSeriesIds =
                playerDataScopeService.getAccessibleSeriesIds(authentication);

        return allSeries.stream()
                .filter(series -> accessibleSeriesIds.contains(series.getId()))
                .toList();
    }

    @GetMapping("/{seriesId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesResponse getSeriesById(
            @PathVariable Long seriesId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);
        return seriesService.getSeriesById(seriesId);
    }

    @GetMapping("/{seriesId}/details")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesDetailsResponse getSeriesDetails(
            @PathVariable Long seriesId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);

        SeriesDetailsResponse response = seriesService.getSeriesDetails(seriesId);

        if (playerDataScopeService.isPlayerDataRestricted(authentication)) {
            java.util.Set<Long> accessibleMatchIds =
                    playerDataScopeService.getAccessibleMatchIds(authentication);
            response.setMatches(
                    (response.getMatches() == null
                            ? List.<com.cricklocal.dto.SeriesMatchResponse>of()
                            : response.getMatches())
                            .stream()
                            .filter(match -> accessibleMatchIds.contains(match.getId()))
                            .toList()
            );
            response.setFixtures(
                    (response.getFixtures() == null
                            ? List.<SeriesFixtureResponse>of()
                            : response.getFixtures())
                            .stream()
                            .filter(fixture -> fixture.matchId() != null
                                    && accessibleMatchIds.contains(fixture.matchId()))
                            .toList()
            );
        }

        if (playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            java.util.Set<Long> accessiblePlayerIds =
                    playerDataScopeService.getAccessiblePlayerIds(authentication);

            if (response.getSeries().getManOfTheSeries() != null
                    && !accessiblePlayerIds.contains(
                            response.getSeries().getManOfTheSeries().playerId())) {
                response.getSeries().setManOfTheSeries(null);
            }
            if (response.getMatches() != null) {
                response.getMatches().forEach(matchResponse -> {
                    if (matchResponse.getManOfTheMatch() != null
                            && !accessiblePlayerIds.contains(
                                    matchResponse.getManOfTheMatch().playerId())) {
                        matchResponse.setManOfTheMatch(null);
                    }
                });
            }

            response.setTopBatsmen(
                    (response.getTopBatsmen() == null
                            ? List.<com.cricklocal.dto.SeriesBattingLeaderResponse>of()
                            : response.getTopBatsmen())
                            .stream()
                            .filter(item -> accessiblePlayerIds.contains(item.playerId()))
                            .toList()
            );
            response.setTopBowlers(
                    (response.getTopBowlers() == null
                            ? List.<com.cricklocal.dto.SeriesBowlingLeaderResponse>of()
                            : response.getTopBowlers())
                            .stream()
                            .filter(item -> accessiblePlayerIds.contains(item.playerId()))
                            .toList()
            );
            response.setTopFielders(
                    (response.getTopFielders() == null
                            ? List.<com.cricklocal.dto.SeriesFieldingLeaderResponse>of()
                            : response.getTopFielders())
                            .stream()
                            .filter(item -> accessiblePlayerIds.contains(item.playerId()))
                            .toList()
            );
        }

        return response;
    }

    @PutMapping("/{seriesId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesResponse updateSeries(
            @PathVariable Long seriesId,
            @Valid @RequestBody UpdateSeriesRequest request) {
        return seriesService.updateSeries(seriesId, request);
    }

    @PostMapping("/{seriesId}/deactivate")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesResponse deactivateSeries(@PathVariable Long seriesId) {
        return seriesService.deactivateSeries(seriesId);
    }

    @PostMapping("/{seriesId}/teams")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication) and @playerDataScopeService.canAccessTeam(#request.teamId, authentication)")
    public SeriesResponse addTeamToSeries(
            @PathVariable Long seriesId,
            @Valid @RequestBody AddTeamToSeriesRequest request) {
        return seriesService.addTeamToSeries(seriesId, request);
    }

    @DeleteMapping("/{seriesId}/teams/{teamId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public SeriesResponse withdrawTeamFromSeries(
            @PathVariable Long seriesId,
            @PathVariable Long teamId) {

        return seriesService.withdrawTeamFromSeries(
                seriesId,
                teamId
        );
    }

    @PutMapping("/{seriesId}/draw")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesResponse updateSeriesDraw(
            @PathVariable Long seriesId,
            @Valid @RequestBody UpdateSeriesDrawRequest request,
            Authentication authentication) {

        for (UpdateSeriesDrawRequest.Assignment assignment : request.assignments()) {
            if (!playerDataScopeService.canAccessTeam(
                    assignment.teamId(), authentication)) {
                throw new AccessDeniedException(
                        "A draw team is outside your workspace");
            }
        }

        return seriesService.updateSeriesDraw(seriesId, request);
    }

    // Kept for backward compatibility with existing clients. Player rosters
    // should normally be managed through the team module.
    @PostMapping("/{seriesId}/players")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication) and @playerDataScopeService.canAccessPlayer(#request.playerId, authentication)")
    public void addPlayerToSeries(
            @PathVariable Long seriesId,
            @Valid @RequestBody AddPlayerToSeriesRequest request) {
        seriesParticipationService.addPlayerToSeries(
                seriesId,
                request.getPlayerId());
    }

    @GetMapping("/{seriesId}/players")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public List<SeriesParticipationResponse> getSeriesParticipants(
            @PathVariable Long seriesId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);

        List<SeriesParticipationResponse> participants =
                seriesParticipationService.getSeriesParticipants(seriesId);

        if (!playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return participants;
        }

        java.util.Set<Long> accessiblePlayerIds =
                playerDataScopeService.getAccessiblePlayerIds(authentication);
        return participants.stream()
                .filter(item -> accessiblePlayerIds.contains(item.getPlayerId()))
                .toList();
    }

    @DeleteMapping("/{seriesId}/players/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessSeries(#seriesId, authentication) and @playerDataScopeService.canAccessPlayer(#playerId, authentication)")
    public void removePlayerFromSeries(
            @PathVariable Long seriesId,
            @PathVariable Long playerId) {
        seriesParticipationService.removePlayerFromSeries(seriesId, playerId);
    }

    @GetMapping("/{seriesId}/stages")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public List<SeriesStageResponse> getStages(
            @PathVariable Long seriesId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);
        return seriesStageService.getStages(seriesId);
    }

    @PutMapping("/{seriesId}/stages")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public List<SeriesStageResponse> updateStages(
            @PathVariable Long seriesId,
            @Valid @RequestBody UpdateSeriesStagesRequest request) {

        return seriesStageService.updateStages(seriesId, request);
    }

    @PutMapping("/{seriesId}/teams/{teamId}/entry-stage")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public TeamEntryStageResponse updateTeamEntryStage(
            @PathVariable Long seriesId,
            @PathVariable Long teamId,
            @Valid @RequestBody UpdateTeamEntryStageRequest request) {

        return seriesStageService.updateTeamEntryStage(
                seriesId,
                teamId,
                request);
    }

    @PostMapping("/{seriesId}/fixtures")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesFixtureResponse createFixture(
            @PathVariable Long seriesId,
            @Valid @RequestBody CreateSeriesFixtureRequest request) {

        return seriesFixtureService.createFixture(seriesId, request);
    }

    @GetMapping("/{seriesId}/fixtures")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public List<SeriesFixtureResponse> getFixtures(
            @PathVariable Long seriesId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);
        return seriesFixtureService.getFixtures(seriesId);
    }

    @GetMapping("/{seriesId}/fixtures/{fixtureId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesFixtureResponse getFixture(
            @PathVariable Long seriesId,
            @PathVariable Long fixtureId,
            Authentication authentication) {
        playerDataScopeService.requireSeriesAccess(seriesId, authentication);
        return seriesFixtureService.getFixture(seriesId, fixtureId);
    }

    @PostMapping("/{seriesId}/fixtures/{fixtureId}/slots/{slotId}/confirm-draw")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesFixtureResponse confirmDrawPoolSelection(
            @PathVariable Long seriesId,
            @PathVariable Long fixtureId,
            @PathVariable Long slotId,
            @Valid @RequestBody ConfirmFixtureDrawSelectionRequest request) {

        return seriesFixtureService.confirmDrawPoolSelection(
                seriesId,
                fixtureId,
                slotId,
                request.drawPoolOptionId()
        );
    }

    @PutMapping("/{seriesId}/fixtures/{fixtureId}/schedule")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesFixtureResponse updateFixtureSchedule(
            @PathVariable Long seriesId,
            @PathVariable Long fixtureId,
            @Valid @RequestBody UpdateSeriesFixtureScheduleRequest request) {

        return seriesFixtureService.updateFixtureSchedule(
                seriesId,
                fixtureId,
                request);
    }
}
