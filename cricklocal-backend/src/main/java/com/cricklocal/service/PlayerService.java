
package com.cricklocal.service;

import com.cricklocal.dto.CreatePlayerRequest;
import com.cricklocal.dto.PlayerResponse;
import com.cricklocal.dto.PlayerTeamResponse;
import com.cricklocal.enums.PlayerScope;
import com.cricklocal.enums.PlayerRole;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;

    public PlayerService(
            PlayerRepository playerRepository,
            TeamPlayerRepository teamPlayerRepository) {
        this.playerRepository = playerRepository;
        this.teamPlayerRepository = teamPlayerRepository;
    }

    @Transactional
    public PlayerResponse createPlayer(CreatePlayerRequest request) {

        Player player = new Player();

        player.setFirstName(request.getFirstName());
        player.setLastName(request.getLastName());
        player.setDisplayName(request.getDisplayName());
        player.setPhone(request.getPhone());
        player.setBattingStyle(request.getBattingStyle());
        player.setBowlingStyle(request.getBowlingStyle());
        player.setRole(
                request.getRole() != null
                        ? request.getRole()
                        : PlayerRole.UNSPECIFIED
        );

        Player savedPlayer = playerRepository.save(player);

        return toPlayerResponse(savedPlayer);
    }

    @Transactional
    public PlayerResponse createLocalPlayer(CreatePlayerRequest request) {

        Player player = new Player();

        player.setFirstName(request.getFirstName());
        player.setLastName(request.getLastName());
        player.setDisplayName(request.getDisplayName());
        player.setPhone(request.getPhone());
        player.setBattingStyle(request.getBattingStyle());
        player.setBowlingStyle(request.getBowlingStyle());
        player.setRole(
                request.getRole() != null
                        ? request.getRole()
                        : PlayerRole.UNSPECIFIED
        );
        player.setScope(PlayerScope.LOCAL);

        Player savedPlayer = playerRepository.save(player);

        return toPlayerResponse(savedPlayer);
    }

    @Transactional(readOnly = true)
    public List<PlayerResponse> getAllPlayers() {

        return playerRepository.findAll()
                .stream()
                .map(this::toPlayerResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlayerResponse> getGlobalPlayers() {

        return playerRepository.findByScope(PlayerScope.GLOBAL)
                .stream()
                .map(this::toPlayerResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlayerResponse> getLocalPlayers() {

        return playerRepository.findByScope(PlayerScope.LOCAL)
                .stream()
                .map(this::toPlayerResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PlayerResponse getPlayerById(Long playerId) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Player not found: " + playerId));

        return toPlayerResponse(player);
    }

    @Transactional
public PlayerResponse updatePlayer(
        Long playerId,
        CreatePlayerRequest request) {

    Player player = playerRepository.findById(playerId)
            .orElseThrow(() ->
                    new ResourceNotFoundException(
                            "Player not found: " + playerId));

    player.setFirstName(request.getFirstName());
    player.setLastName(request.getLastName());
    player.setDisplayName(request.getDisplayName());
    player.setPhone(request.getPhone());
    player.setBattingStyle(request.getBattingStyle());
    player.setBowlingStyle(request.getBowlingStyle());
    player.setRole(
            request.getRole() != null
                    ? request.getRole()
                    : PlayerRole.UNSPECIFIED
    );

    return toPlayerResponse(playerRepository.save(player));
}

@Transactional
public PlayerResponse deactivatePlayer(Long playerId) {

    Player player = playerRepository.findById(playerId)
            .orElseThrow(() ->
                    new ResourceNotFoundException(
                            "Player not found: " + playerId));

    if (!Boolean.TRUE.equals(player.getActive())) {
        return toPlayerResponse(player);
    }

    boolean hasActiveTeamMembership =
            !teamPlayerRepository.findByPlayerAndActiveTrue(player).isEmpty();

    if (hasActiveTeamMembership) {
        throw new IllegalArgumentException(
                "Remove the player from all active team rosters before deactivating");
    }

    player.setActive(false);

    return toPlayerResponse(playerRepository.save(player));
}

    @Transactional
    public PlayerResponse activatePlayer(Long playerId) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Player not found: " + playerId));

        player.setActive(true);

        return toPlayerResponse(playerRepository.save(player));
    }

    private PlayerResponse toPlayerResponse(Player player) {

        PlayerResponse response = new PlayerResponse();

        response.setId(player.getId());
        response.setFirstName(player.getFirstName());
        response.setLastName(player.getLastName());
        response.setDisplayName(player.getDisplayName());
        response.setPhone(player.getPhone());
        response.setBattingStyle(player.getBattingStyle());
        response.setBowlingStyle(player.getBowlingStyle());
        response.setRole(player.getRole());
        response.setScope(player.getScope());
        response.setActive(player.getActive());
        response.setCreatedAt(player.getCreatedAt());
        response.setPhotoUrl("/api/public/players/" + player.getId() + "/photo");

        List<PlayerTeamResponse> teams = teamPlayerRepository
                .findByPlayerAndActiveTrue(player)
                .stream()
                .map(this::toPlayerTeamResponse)
                .toList();

        response.setTeams(teams);

        return response;
    }

    private PlayerTeamResponse toPlayerTeamResponse(
            TeamPlayer teamPlayer) {

        PlayerTeamResponse response = new PlayerTeamResponse();

        response.setTeamId(teamPlayer.getTeam().getId());
        response.setTeamName(teamPlayer.getTeam().getName());
        response.setShortName(teamPlayer.getTeam().getShortName());
        response.setJerseyNumber(teamPlayer.getJerseyNumber());
        response.setJoinedAt(teamPlayer.getJoinedAt());
        response.setLeftAt(teamPlayer.getLeftAt());

        return response;
    }
}