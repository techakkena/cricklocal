package com.cricklocal.controller;

import com.cricklocal.dto.AddPlayerToTeamRequest;
import com.cricklocal.dto.TeamCaptainResponse;
import com.cricklocal.dto.TeamRosterPlayerResponse;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


import java.time.Instant;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/teams")
public class TeamPlayerController {

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final MatchLineupRepository matchLineupRepository;

    public TeamPlayerController(
            TeamRepository teamRepository,
            PlayerRepository playerRepository,
            TeamPlayerRepository teamPlayerRepository,
            MatchLineupRepository matchLineupRepository) {

        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.matchLineupRepository = matchLineupRepository;
    }

    @PostMapping("/{teamId}/players/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamRosterPlayerResponse addPlayerToTeam(
            @PathVariable Long teamId,
            @PathVariable Long playerId,
            @Valid @RequestBody AddPlayerToTeamRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Player not found"));

        if (!Boolean.TRUE.equals(player.getActive())) {
                throw new IllegalArgumentException(
                     "Inactive players cannot be added to a team");
        }

        Optional<TeamPlayer> existingMembership =
                teamPlayerRepository.findByTeamAndPlayer(team, player);

        if (existingMembership.isPresent()) {

            TeamPlayer teamPlayer = existingMembership.get();

            if (!Boolean.TRUE.equals(teamPlayer.getActive())) {

                boolean activeOnAnotherTeamOfSameSeries =
                        teamPlayerRepository
                                .existsActiveMembershipInAnotherTeamOfSameSeries(
                                        player,
                                        team);

                if (activeOnAnotherTeamOfSameSeries) {
                    throw new IllegalArgumentException(
                            "Player is already assigned to another team in this series");
                }

                if (teamPlayerRepository
                        .existsByTeamAndJerseyNumberAndActiveTrue(
                                team,
                                request.getJerseyNumber())) {

                    throw new IllegalArgumentException(
                            "Jersey number is already assigned to an active player");
                }

                teamPlayer.setJerseyNumber(
                        request.getJerseyNumber());

                teamPlayer.setActive(true);
                teamPlayer.setLeftAt(null);

                TeamPlayer savedTeamPlayer =
                        teamPlayerRepository.save(teamPlayer);

                return toTeamRosterPlayerResponse(savedTeamPlayer);
            }

            throw new IllegalArgumentException(
                    "Player is already a member of this team");
        }

        boolean activeOnAnotherTeamOfSameSeries =
                teamPlayerRepository
                        .existsActiveMembershipInAnotherTeamOfSameSeries(
                                player,
                                team);

        if (activeOnAnotherTeamOfSameSeries) {
            throw new IllegalArgumentException(
                    "Player is already assigned to another team in this series");
        }

        if (teamPlayerRepository
                .existsByTeamAndJerseyNumberAndActiveTrue(
                        team,
                        request.getJerseyNumber())) {

            throw new IllegalArgumentException(
                    "Jersey number is already assigned to an active player");
        }

        TeamPlayer teamPlayer = new TeamPlayer();

        teamPlayer.setTeam(team);
        teamPlayer.setPlayer(player);
        teamPlayer.setJerseyNumber(
                request.getJerseyNumber());

        TeamPlayer savedTeamPlayer =
                teamPlayerRepository.save(teamPlayer);

        return toTeamRosterPlayerResponse(savedTeamPlayer);
    }

    @PutMapping("/{teamId}/players/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public TeamRosterPlayerResponse updateTeamPlayer(
                @PathVariable Long teamId,
                @PathVariable Long playerId,
                @Valid @RequestBody AddPlayerToTeamRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Player not found"));

        if (!Boolean.TRUE.equals(player.getActive())) {
                throw new IllegalArgumentException(
                        "Inactive players cannot be updated in a team roster");
        }

        TeamPlayer teamPlayer =
                teamPlayerRepository.findByTeamAndPlayer(team, player)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Player is not a member of this team"));

        if (!Boolean.TRUE.equals(teamPlayer.getActive())) {
                throw new IllegalArgumentException(
                        "Cannot update an inactive team membership");
        }

        boolean jerseyNumberAlreadyUsed =
                teamPlayerRepository.findByTeamAndActiveTrue(team)
                        .stream()
                        .anyMatch(existing ->
                                !existing.getPlayer().getId().equals(playerId)
                                        && existing.getJerseyNumber().equals(
                                                request.getJerseyNumber()));

        if (jerseyNumberAlreadyUsed) {
                throw new IllegalArgumentException(
                        "Jersey number is already assigned to another active player");
        }

        teamPlayer.setJerseyNumber(request.getJerseyNumber());

        TeamPlayer savedTeamPlayer =
                teamPlayerRepository.save(teamPlayer);

        return toTeamRosterPlayerResponse(savedTeamPlayer);
    }

    @GetMapping("/{teamId}/players")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<TeamRosterPlayerResponse> getTeamPlayers(
            @PathVariable Long teamId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        return teamPlayerRepository
                .findByTeamAndActiveTrue(team)
                .stream()
                .map(this::toTeamRosterPlayerResponse)
                .toList();
    }

    @GetMapping("/{teamId}/captain")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public ResponseEntity<TeamCaptainResponse> getCaptain(
                @PathVariable Long teamId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        TeamPlayer captain = team.getCaptain();

        // No active captain assigned.
        if (captain == null || !Boolean.TRUE.equals(captain.getActive())) {
                return ResponseEntity.noContent().build();
        }

        TeamCaptainResponse response = new TeamCaptainResponse();

        response.setTeamId(team.getId());
        response.setTeamName(team.getName());
        response.setShortName(team.getShortName());
        response.setTeamPlayerId(captain.getId());
        response.setPlayerId(captain.getPlayer().getId());
        response.setDisplayName(captain.getPlayer().getDisplayName());
        response.setJerseyNumber(captain.getJerseyNumber());
        response.setActive(captain.getActive());

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{teamId}/players/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).DELETE)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removePlayerFromTeam(
            @PathVariable Long teamId,
            @PathVariable Long playerId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Player not found"));

        TeamPlayer teamPlayer =
                teamPlayerRepository
                        .findByTeamAndPlayer(team, player)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Player is not a member of this team"));

        if (!Boolean.TRUE.equals(teamPlayer.getActive())) {
            throw new IllegalArgumentException(
                    "Player is already inactive in this team");
        }

        if (matchLineupRepository
                .existsByTeamAndPlayerInFinalizedPlayingXI(
                        team,
                        player)) {

            throw new IllegalArgumentException(
                    "Player cannot be removed because they are part of a finalized Playing XI");
        }

        if (team.getCaptain() != null
                && team.getCaptain()
                        .getId()
                        .equals(teamPlayer.getId())) {

            team.setCaptain(null);
            teamRepository.save(team);
        }

        teamPlayer.setActive(false);
        teamPlayer.setLeftAt(Instant.now());

        teamPlayerRepository.save(teamPlayer);
    }

    @PutMapping("/{teamId}/captain/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
    public TeamCaptainResponse setCaptain(
            @PathVariable Long teamId,
            @PathVariable Long playerId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Player not found"));

        TeamPlayer teamPlayer =
                teamPlayerRepository
                        .findByTeamAndPlayer(team, player)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Player is not a member of this team"));

        if (!Boolean.TRUE.equals(teamPlayer.getActive())) {
            throw new IllegalArgumentException(
                    "Captain must be an active player of this team");
        }

        team.setCaptain(teamPlayer);
        teamRepository.save(team);

        TeamCaptainResponse response =
                new TeamCaptainResponse();

        response.setTeamId(team.getId());
        response.setTeamName(team.getName());
        response.setShortName(team.getShortName());
        response.setTeamPlayerId(teamPlayer.getId());
        response.setPlayerId(player.getId());
        response.setDisplayName(player.getDisplayName());
        response.setJerseyNumber(
                teamPlayer.getJerseyNumber());
        response.setActive(teamPlayer.getActive());

        return response;
    }

    private TeamRosterPlayerResponse toTeamRosterPlayerResponse(
            TeamPlayer teamPlayer) {

        TeamRosterPlayerResponse response =
                new TeamRosterPlayerResponse();

        response.setTeamPlayerId(teamPlayer.getId());
        response.setPlayerId(
                teamPlayer.getPlayer().getId());
        response.setDisplayName(
                teamPlayer.getPlayer().getDisplayName());
        response.setJerseyNumber(
                teamPlayer.getJerseyNumber());
        response.setJoinedAt(
                teamPlayer.getJoinedAt());
        response.setLeftAt(
                teamPlayer.getLeftAt());
        response.setActive(
                teamPlayer.getActive());

        return response;
    }
}