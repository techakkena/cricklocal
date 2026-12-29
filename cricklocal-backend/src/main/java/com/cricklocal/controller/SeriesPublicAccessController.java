package com.cricklocal.controller;

import com.cricklocal.dto.PublicSeriesSearchResultResponse;
import com.cricklocal.dto.SeriesDetailsResponse;
import com.cricklocal.dto.SeriesPublicAccessResponse;
import com.cricklocal.entity.Series;
import com.cricklocal.service.SeriesPublicAccessService;
import com.cricklocal.service.SeriesFixtureService;
import com.cricklocal.service.SeriesService;

import com.cricklocal.dto.PublicTeamSquadPlayerResponse;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/series")
public class SeriesPublicAccessController {

    private final SeriesPublicAccessService accessService;
    private final SeriesService seriesService;
    private final SeriesFixtureService seriesFixtureService;
    private final TeamPlayerRepository teamPlayerRepository;
    private final SeriesTeamRepository seriesTeamRepository;

    public SeriesPublicAccessController(
            SeriesPublicAccessService accessService,
            SeriesService seriesService,
            SeriesFixtureService seriesFixtureService,
            TeamPlayerRepository teamPlayerRepository,
            SeriesTeamRepository seriesTeamRepository) {

        this.accessService = accessService;
        this.seriesService = seriesService;
        this.seriesFixtureService = seriesFixtureService;
        this.teamPlayerRepository = teamPlayerRepository;
        this.seriesTeamRepository = seriesTeamRepository;
    }

    @GetMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    public SeriesPublicAccessResponse getActiveAccess(
            @PathVariable Long seriesId) {
        return accessService.getActiveAccess(seriesId);
    }

    @PostMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public SeriesPublicAccessResponse generateAccess(
            @PathVariable Long seriesId) {
        return accessService.generateAccess(seriesId);
    }

    @DeleteMapping("/{seriesId}/public-access")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'SERIES', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessSeries(#seriesId, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeAccess(@PathVariable Long seriesId) {
        accessService.revokeAccess(seriesId);
    }

    // Authenticated users of every role can discover only series whose owner
    // has explicitly enabled Public Access. Private workspace series stay private.
    @GetMapping("/discovery/search")
    public List<PublicSeriesSearchResultResponse> searchPublishedSeries(
            @RequestParam("q") String query) {
        return accessService.searchPublishedSeries(query);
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

    @GetMapping("/public/{token}/teams/{teamId}/squad")
    public List<PublicTeamSquadPlayerResponse> getPublicTeamSquad(
            @PathVariable String token,
            @PathVariable Long teamId) {

        Series series = accessService.validateAccess(token);

        boolean belongsToSeries =
                seriesTeamRepository.existsBySeries_IdAndTeam_Id(
                        series.getId(),
                        teamId
                );

        if (!belongsToSeries) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Team not found in this public series"
            );
        }

        return teamPlayerRepository
                .findActivePublicRosterByTeamId(teamId)
                .stream()
                .map(teamPlayer -> {

                    TeamPlayer captain =
                            teamPlayer.getTeam().getCaptain();

                    boolean isCaptain =
                            captain != null
                                    && captain.getId().equals(
                                            teamPlayer.getId()
                                    );

                    return new PublicTeamSquadPlayerResponse(
                            teamPlayer.getPlayer().getId(),
                            teamPlayer.getPlayer().getDisplayName(),
                            teamPlayer.getJerseyNumber(),
                            isCaptain
                    );
                })
                .toList();
    }
}