package com.cricklocal.service;

import com.cricklocal.dto.PublicRosterAccessResponse;
import com.cricklocal.dto.PublicTeamRosterResponse;
import com.cricklocal.dto.PublicWorkspaceRosterResponse;
import com.cricklocal.dto.PublicRosterPlayerResponse;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.entity.Workspace;
import com.cricklocal.entity.WorkspacePublicRosterAccess;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.WorkspacePublicRosterAccessRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.Comparator;
import java.util.List;

@Service
public class WorkspacePublicRosterAccessService {

    private static final int TOKEN_BYTES = 32;

    private final PlayerDataScopeService playerDataScopeService;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspacePublicRosterAccessRepository accessRepository;
    private final TeamRepository teamRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public WorkspacePublicRosterAccessService(
            PlayerDataScopeService playerDataScopeService,
            WorkspaceRepository workspaceRepository,
            WorkspacePublicRosterAccessRepository accessRepository,
            TeamRepository teamRepository,
            TeamPlayerRepository teamPlayerRepository) {
        this.playerDataScopeService = playerDataScopeService;
        this.workspaceRepository = workspaceRepository;
        this.accessRepository = accessRepository;
        this.teamRepository = teamRepository;
        this.teamPlayerRepository = teamPlayerRepository;
    }

    @Transactional(readOnly = true)
    public PublicRosterAccessResponse getCurrentAccess(Authentication authentication) {
        Workspace workspace = getCurrentWorkspace(authentication);

        return accessRepository.findByWorkspace_Id(workspace.getId())
                .map(this::toResponse)
                .orElseGet(() -> new PublicRosterAccessResponse(false, null, null));
    }

    @Transactional
    public PublicRosterAccessResponse generateCurrentAccess(Authentication authentication) {
        Workspace workspace = getCurrentWorkspace(authentication);

        WorkspacePublicRosterAccess access = accessRepository
                .findByWorkspace_Id(workspace.getId())
                .orElseGet(() -> {
                    WorkspacePublicRosterAccess created =
                            new WorkspacePublicRosterAccess();
                    created.setWorkspace(workspace);
                    return created;
                });

        if (!access.isActive()) {
            access.setAccessToken(generateToken());
            access.setActive(true);
            access.setRevokedAt(null);
        } else if (access.getAccessToken() == null
                || access.getAccessToken().isBlank()) {
            access.setAccessToken(generateToken());
        }

        return toResponse(accessRepository.save(access));
    }

    @Transactional
    public void revokeCurrentAccess(Authentication authentication) {
        Workspace workspace = getCurrentWorkspace(authentication);

        accessRepository.findByWorkspace_Id(workspace.getId())
                .filter(WorkspacePublicRosterAccess::isActive)
                .ifPresent(access -> {
                    access.setActive(false);
                    access.setRevokedAt(java.time.Instant.now());
                    accessRepository.save(access);
                });
    }

    @Transactional(readOnly = true)
    public PublicWorkspaceRosterResponse getPublicRoster(String token) {
        if (token == null || token.isBlank()) {
            throw publicLinkNotFound();
        }

        WorkspacePublicRosterAccess access = accessRepository
                .findByAccessTokenAndActiveTrue(token)
                .orElseThrow(this::publicLinkNotFound);

        Workspace workspace = access.getWorkspace();
        List<Team> workspaceTeams =
                WorkspaceService.LEGACY_WORKSPACE_NAME.equals(workspace.getName())
                        ? teamRepository.findByWorkspace_IdOrWorkspaceIsNull(workspace.getId())
                        : teamRepository.findByWorkspace_Id(workspace.getId());

        List<PublicTeamRosterResponse> teams = workspaceTeams.stream()
                .filter(team -> Boolean.TRUE.equals(team.getActive()))
                .sorted(Comparator.comparing(
                        Team::getName,
                        String.CASE_INSENSITIVE_ORDER))
                .map(this::toPublicTeamRoster)
                .toList();

        return new PublicWorkspaceRosterResponse(workspace.getName(), teams);
    }

    private Workspace getCurrentWorkspace(Authentication authentication) {
        if (!playerDataScopeService.canManageWorkspacePublicRoster(authentication)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only workspace Admins can manage a public team directory link");
        }

        Long workspaceId =
                playerDataScopeService.getCurrentWorkspaceId(authentication);

        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Current workspace was not found"));
    }

    private PublicTeamRosterResponse toPublicTeamRoster(Team team) {
        List<PublicRosterPlayerResponse> players =
                teamPlayerRepository.findActivePublicRosterByTeamId(team.getId())
                        .stream()
                        .map(this::toPublicPlayer)
                        .toList();

        return new PublicTeamRosterResponse(
                team.getName(),
                team.getShortName(),
                team.getCity(),
                players
        );
    }

    private PublicRosterPlayerResponse toPublicPlayer(TeamPlayer teamPlayer) {
        TeamPlayer captain = teamPlayer.getTeam().getCaptain();
        boolean isCaptain = captain != null
                && captain.getId().equals(teamPlayer.getId());

        return new PublicRosterPlayerResponse(
                teamPlayer.getPlayer().getDisplayName(),
                teamPlayer.getJerseyNumber(),
                isCaptain
        );
    }

    private PublicRosterAccessResponse toResponse(
            WorkspacePublicRosterAccess access) {
        return new PublicRosterAccessResponse(
                access.isActive(),
                access.isActive() ? access.getAccessToken() : null,
                access.getCreatedAt()
        );
    }

    private ResponseStatusException publicLinkNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Public team roster link not found or revoked");
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);

        StringBuilder token = new StringBuilder(TOKEN_BYTES * 2);
        for (byte value : bytes) {
            token.append(String.format("%02x", value & 0xff));
        }
        return token.toString();
    }
}
