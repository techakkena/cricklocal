package com.cricklocal.controller;

import com.cricklocal.dto.AddPlayerToTeamRequest;
import com.cricklocal.dto.TeamCaptainResponse;
import com.cricklocal.dto.TeamRosterPlayerResponse;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;


import java.time.Instant;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/teams")
public class TeamPlayerController {

    private static final List<MatchStatus> BLOCKING_MATCH_STATUSES =
            List.of(MatchStatus.SCHEDULED, MatchStatus.LIVE);

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final PlayerDataScopeService playerDataScopeService;

    public TeamPlayerController(
            TeamRepository teamRepository,
            PlayerRepository playerRepository,
            TeamPlayerRepository teamPlayerRepository,
            MatchLineupRepository matchLineupRepository,
            PlayerDataScopeService playerDataScopeService) {

        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.playerDataScopeService = playerDataScopeService;
    }

    @PostMapping("/{teamId}/players/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessTeam(#teamId, authentication) and @playerDataScopeService.canAccessPlayer(#playerId, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamRosterPlayerResponse addPlayerToTeam(
            @PathVariable Long teamId,
            @PathVariable Long playerId,
            @Valid @RequestBody AddPlayerToTeamRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        if (!Boolean.TRUE.equals(team.getActive())) {
            throw new IllegalArgumentException(
                    "Players cannot be assigned to an inactive team");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Player not found"));

        if (!Boolean.TRUE.equals(player.getActive())) {
                throw new IllegalArgumentException(
                     "Inactive players cannot be added to a team");
        }

        ensurePlayerCanBeAssignedToTeam(player, team);

        Optional<TeamPlayer> existingMembership =
                teamPlayerRepository.findByTeamAndPlayer(team, player);

        if (existingMembership.isPresent()) {

            TeamPlayer teamPlayer = existingMembership.get();

            if (!Boolean.TRUE.equals(teamPlayer.getActive())) {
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
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessTeam(#teamId, authentication) and @playerDataScopeService.canAccessPlayer(#playerId, authentication)")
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
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public List<TeamRosterPlayerResponse> getTeamPlayers(
            @PathVariable Long teamId,
            Authentication authentication) {

        playerDataScopeService.requireTeamAccess(teamId, authentication);

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        List<TeamRosterPlayerResponse> roster = teamPlayerRepository
                .findByTeamAndActiveTrue(team)
                .stream()
                .map(this::toTeamRosterPlayerResponse)
                .toList();

        if (!playerDataScopeService.isReadOnlyScopedUser(authentication)) {
            return roster;
        }

        java.util.Set<Long> accessiblePlayerIds =
                playerDataScopeService.getAccessiblePlayerIds(authentication);
        return roster.stream()
                .filter(player -> accessiblePlayerIds.contains(player.getPlayerId()))
                .toList();
    }

    @GetMapping("/{teamId}/captain")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public ResponseEntity<TeamCaptainResponse> getCaptain(
                @PathVariable Long teamId,
                Authentication authentication) {

        playerDataScopeService.requireTeamAccess(teamId, authentication);

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        TeamPlayer captain = team.getCaptain();

        // Do not reveal another player's profile through the captain endpoint.
        if (captain == null
                || !Boolean.TRUE.equals(captain.getActive())
                || (playerDataScopeService.isReadOnlyScopedUser(authentication)
                && !playerDataScopeService.canAccessPlayer(
                        captain.getPlayer().getId(), authentication))) {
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
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessTeam(#teamId, authentication) and @playerDataScopeService.canAccessPlayer(#playerId, authentication)")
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

        List<Match> openMatches =
                teamPlayerRepository.findOpenMatchesForPlayer(
                        player,
                        BLOCKING_MATCH_STATUSES);

        if (!openMatches.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    buildScheduledMatchMessage(player, openMatches.get(0)));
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

    @DeleteMapping("/{teamId}/players")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void removeAllPlayersFromTeam(
            @PathVariable Long teamId,
            Authentication authentication) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Team not found"));

        List<TeamPlayer> activeRoster =
                teamPlayerRepository.findByTeamAndActiveTrue(team);

        // Validate the whole roster before changing anything. This keeps the
        // operation atomic from the user's perspective if a fixture is open.
        for (TeamPlayer teamPlayer : activeRoster) {
            Long playerId = teamPlayer.getPlayer().getId();

            if (!playerDataScopeService.canAccessPlayer(playerId, authentication)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You do not have permission to release every player in this team's roster");
            }

            List<Match> openMatches =
                    teamPlayerRepository.findOpenMatchesForPlayer(
                            teamPlayer.getPlayer(),
                            BLOCKING_MATCH_STATUSES);

            if (!openMatches.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot clear " + team.getName() + "'s roster. "
                                + buildScheduledMatchMessage(
                                        teamPlayer.getPlayer(),
                                        openMatches.get(0))
                                + " No players were removed.");
            }
        }

        if (team.getCaptain() != null) {
            team.setCaptain(null);
            teamRepository.save(team);
        }

        if (activeRoster.isEmpty()) {
            return;
        }

        Instant leftAt = Instant.now();
        for (TeamPlayer teamPlayer : activeRoster) {
            teamPlayer.setActive(false);
            teamPlayer.setLeftAt(leftAt);
        }

        teamPlayerRepository.saveAll(activeRoster);
    }

    @PutMapping("/{teamId}/captain/{playerId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessTeam(#teamId, authentication) and @playerDataScopeService.canAccessPlayer(#playerId, authentication)")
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

    private void ensurePlayerCanBeAssignedToTeam(
                Player player,
                Team targetTeam) {

        // A player can represent different teams in different series.
        // But the player cannot represent two teams in the same series.
        if (teamPlayerRepository.existsAssignmentInAnotherTeamOfActiveSeries(
                player,
                targetTeam)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Player is already allocated to another team in this series. "
                                + "A player can represent only one team in a series."
                );
        }
   }

    private String buildScheduledMatchMessage(Player player, Match match) {
        String scheduledAt = match.getScheduledAt() == null
                ? "a time not specified"
                : match.getScheduledAt().toString();

        return "Cannot transfer " + player.getDisplayName()
                + " because the player has a " + match.getStatus()
                + " match '" + match.getName() + "' scheduled at " + scheduledAt
                + ". Complete, abandon, or cancel the fixture before removing or reassigning this player.";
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