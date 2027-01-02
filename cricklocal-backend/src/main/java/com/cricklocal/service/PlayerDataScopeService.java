package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.SeriesParticipation;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.InningsRepository;
import com.cricklocal.repository.AdminRoleHistoryRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.SeriesParticipationRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Set;
import java.time.temporal.ChronoUnit;

@Service("playerDataScopeService")
public class PlayerDataScopeService {

    private final AuthenticationService authenticationService;
    // Kept in the constructor for compatibility with existing focused tests
    // and service wiring. Trial permissions are intentionally not used for
    // workspace-wide data visibility.
    private final AdminAccessService adminAccessService;
    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final MatchRepository matchRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesParticipationRepository seriesParticipationRepository;
    private final InningsRepository inningsRepository;
    private final AdminRoleHistoryRepository adminRoleHistoryRepository;
    private final TeamRepository teamRepository;
    private final SeriesRepository seriesRepository;

    public PlayerDataScopeService(
            AuthenticationService authenticationService,
            AdminAccessService adminAccessService,
            PlayerRepository playerRepository,
            TeamPlayerRepository teamPlayerRepository,
            MatchRepository matchRepository,
            MatchLineupRepository matchLineupRepository,
            SeriesTeamRepository seriesTeamRepository,
            SeriesParticipationRepository seriesParticipationRepository,
            InningsRepository inningsRepository,
            AdminRoleHistoryRepository adminRoleHistoryRepository,
            TeamRepository teamRepository,
            SeriesRepository seriesRepository) {
        this.authenticationService = authenticationService;
        this.adminAccessService = adminAccessService;
        this.playerRepository = playerRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.matchRepository = matchRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.seriesParticipationRepository = seriesParticipationRepository;
        this.inningsRepository = inningsRepository;
        this.adminRoleHistoryRepository = adminRoleHistoryRepository;
        this.teamRepository = teamRepository;
        this.seriesRepository = seriesRepository;
    }

    public boolean isPlayer(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return false;
        }

        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        return user != null
                && user.getRole() == UserRole.PLAYER
                && user.getAccountStatus()
                        == com.cricklocal.entity.UserAccountStatus.ACTIVE
                && Boolean.TRUE.equals(user.getActive());
    }

    /**
     * Backward-compatible guard used by older controllers. Every authenticated
     * non-Super-Admin account is workspace-scoped, including permanent Admins
     * and active standard-trial PLAYERS.
     */
    @Transactional(readOnly = true)
    public boolean isReadOnlyScopedUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return false;
        }
        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        return user != null
                && user.getRole() != UserRole.SUPER_ADMIN
                && user.getAccountStatus() == com.cricklocal.entity.UserAccountStatus.ACTIVE
                && Boolean.TRUE.equals(user.getActive());
    }

    @Transactional(readOnly = true)
    public Player requireCurrentPlayer(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);

        if (user.getRole() != UserRole.PLAYER) {
            throw new AccessDeniedException("PLAYER access is required");
        }

        Player player = playerRepository.findByUser(user)
                .orElseThrow(() -> new AccessDeniedException(
                        "Your login is not linked to a player profile. Please contact your team administrator."));

        if (!Boolean.TRUE.equals(player.getActive())) {
            throw new AccessDeniedException(
                    "Your player profile is inactive. Please contact your team administrator.");
        }

        return player;
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleTeamIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> teamIds = new LinkedHashSet<>();

        if (hasWorkspaceWideVisibility(user)) {
            Long workspaceId = workspaceId(user);
            if (workspaceId == null) {
                return teamIds;
            }
            (isLegacyWorkspace(user)
                    ? teamRepository.findByWorkspace_IdOrWorkspaceIsNull(workspaceId)
                    : teamRepository.findByWorkspace_Id(workspaceId))
                    .forEach(team -> teamIds.add(team.getId()));
            // Preserve records the user created during their initial Admin trial
            // before joining another workspace.
            for (com.cricklocal.entity.Team team :
                    teamRepository.findByCreatedBy_Id(user.getId())) {
                if (wasCreatedDuringAdminPeriod(user, team.getCreatedAt())) {
                    teamIds.add(team.getId());
                }
            }
            return teamIds;
        }

        if (user.getRole() == UserRole.PLAYER) {
            Player player = playerRepository.findByUser(user).orElse(null);
            if (player != null && Boolean.TRUE.equals(player.getActive())) {
                for (TeamPlayer membership :
                        teamPlayerRepository.findByPlayerAndActiveTrue(player)) {
                    if (Boolean.TRUE.equals(membership.getTeam().getActive())) {
                        teamIds.add(membership.getTeam().getId());
                    }
                }
            }
        }

        // Users can keep reading records they created during an Admin-feature period.
        for (com.cricklocal.entity.Team team :
                teamRepository.findByCreatedBy_Id(user.getId())) {
            if (wasCreatedDuringAdminPeriod(user, team.getCreatedAt())) {
                teamIds.add(team.getId());
            }
        }

        return teamIds;
    }

    @Transactional(readOnly = true)
    public void requireTeamAccess(Long teamId, Authentication authentication) {
        if (!canAccessTeam(teamId, authentication)) {
            throw new AccessDeniedException("This team is outside your workspace or permitted player records");
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleMatchIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> matchIds = new LinkedHashSet<>();

        if (hasWorkspaceWideVisibility(user)) {
            Long workspaceId = workspaceId(user);
            if (workspaceId == null) {
                return matchIds;
            }
            (isLegacyWorkspace(user)
                    ? matchRepository.findAllByWorkspace_IdOrWorkspaceIsNull(workspaceId)
                    : matchRepository.findAllByWorkspace_Id(workspaceId))
                    .forEach(match -> matchIds.add(match.getId()));
            for (Match match : matchRepository.findByCreatedBy_Id(user.getId())) {
                if (wasCreatedDuringAdminPeriod(user, match.getCreatedAt())) {
                    matchIds.add(match.getId());
                }
            }
            return matchIds;
        }

        if (user.getRole() == UserRole.PLAYER) {
            Player player = playerRepository.findByUser(user).orElse(null);
            if (player != null && Boolean.TRUE.equals(player.getActive())) {
                // Fixtures for every team the player currently belongs to.
                for (Match match : matchRepository.findMatchesForActivePlayerTeams(player)) {
                    matchIds.add(match.getId());
                }

                // Preserve access to historical matches in which the player appeared.
                matchLineupRepository.findPlayerMatchHistory(player)
                        .forEach(lineup -> matchIds.add(lineup.getMatch().getId()));
            }
        }

        // Keep records created by this user during an Admin-feature period readable.
        for (Match match : matchRepository.findByCreatedBy_Id(user.getId())) {
            if (wasCreatedDuringAdminPeriod(user, match.getCreatedAt())) {
                matchIds.add(match.getId());
            }
        }

        return matchIds;
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleSeriesIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> seriesIds = new LinkedHashSet<>();

        if (hasWorkspaceWideVisibility(user)) {
            Long workspaceId = workspaceId(user);
            if (workspaceId == null) {
                return seriesIds;
            }
            (isLegacyWorkspace(user)
                    ? seriesRepository.findByWorkspace_IdOrWorkspaceIsNull(workspaceId)
                    : seriesRepository.findByWorkspace_Id(workspaceId))
                    .forEach(series -> seriesIds.add(series.getId()));
            for (com.cricklocal.entity.Series series :
                    seriesRepository.findByCreatedBy_Id(user.getId())) {
                if (wasCreatedDuringAdminPeriod(user, series.getCreatedAt())) {
                    seriesIds.add(series.getId());
                }
            }
            return seriesIds;
        }

        if (user.getRole() == UserRole.PLAYER) {
            Player player = playerRepository.findByUser(user).orElse(null);
            if (player != null && Boolean.TRUE.equals(player.getActive())) {
                Set<Long> participantTeamIds = new LinkedHashSet<>();
                for (TeamPlayer membership :
                        teamPlayerRepository.findByPlayerAndActiveTrue(player)) {
                    if (Boolean.TRUE.equals(membership.getTeam().getActive())) {
                        participantTeamIds.add(membership.getTeam().getId());
                    }
                }
                if (!participantTeamIds.isEmpty()) {
                    for (SeriesTeam membership :
                            seriesTeamRepository.findByTeam_IdIn(participantTeamIds)) {
                        seriesIds.add(membership.getSeries().getId());
                    }
                }
                for (SeriesParticipation participation :
                        seriesParticipationRepository.findByPlayerAndActiveTrue(player)) {
                    seriesIds.add(participation.getSeries().getId());
                }
            }
        }

        // Series created by the user during an Admin-feature period remain readable.
        for (com.cricklocal.entity.Series series :
                seriesRepository.findByCreatedBy_Id(user.getId())) {
            if (wasCreatedDuringAdminPeriod(user, series.getCreatedAt())) {
                seriesIds.add(series.getId());
            }
        }

        // A series containing one of the user's historical Admin-created matches
        // is also needed to navigate and display those matches.
        for (Match match : matchRepository.findAllById(
                getAccessibleMatchIds(authentication))) {
            if (match.getSeries() != null) {
                seriesIds.add(match.getSeries().getId());
            }
        }

        return seriesIds;
    }

    @Transactional(readOnly = true)
    public boolean canAccessMatch(
            Long matchId,
            Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }
        Long currentWorkspaceId = workspaceId(user);
        boolean belongsToWorkspace = currentWorkspaceId != null
                && matchRepository.existsByIdAndWorkspace_Id(matchId, currentWorkspaceId);
        if (!belongsToWorkspace && isLegacyWorkspace(user)) {
            belongsToWorkspace = matchRepository.existsByIdAndWorkspaceIsNull(matchId);
        }
        if (belongsToWorkspace) {
            return hasWorkspaceWideVisibility(user)
                    || getAccessibleMatchIds(authentication).contains(matchId);
        }
        Match ownMatch = matchRepository.findById(matchId).orElse(null);
        if (ownMatch == null) {
            return hasWorkspaceWideVisibility(user);
        }
        return ownMatch != null
                && ownMatch.getCreatedBy() != null
                && user.getId().equals(ownMatch.getCreatedBy().getId())
                && wasCreatedDuringAdminPeriod(user, ownMatch.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public boolean canAccessSeries(
            Long seriesId,
            Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }
        Long currentWorkspaceId = workspaceId(user);
        boolean belongsToWorkspace = currentWorkspaceId != null
                && seriesRepository.existsByIdAndWorkspace_Id(seriesId, currentWorkspaceId);
        if (!belongsToWorkspace && isLegacyWorkspace(user)) {
            belongsToWorkspace = seriesRepository.existsByIdAndWorkspaceIsNull(seriesId);
        }
        if (belongsToWorkspace) {
            return hasWorkspaceWideVisibility(user)
                    || getAccessibleSeriesIds(authentication).contains(seriesId);
        }
        com.cricklocal.entity.Series ownSeries =
                seriesRepository.findById(seriesId).orElse(null);
        if (ownSeries == null) {
            return hasWorkspaceWideVisibility(user);
        }
        return ownSeries != null
                && ownSeries.getCreatedBy() != null
                && user.getId().equals(ownSeries.getCreatedBy().getId())
                && wasCreatedDuringAdminPeriod(user, ownSeries.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public boolean canAccessInnings(
            Long inningsId,
            Authentication authentication) {
        Long matchId = inningsRepository.findMatchIdById(inningsId)
                .orElse(null);

        return matchId != null && canAccessMatch(matchId, authentication);
    }

    @Transactional(readOnly = true)
    public boolean canAccessPlayerHistory(
            Long playerId,
            Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }
        Long workspaceId = workspaceId(user);
        boolean belongsToWorkspace = workspaceId != null
                && playerRepository.existsByIdAndWorkspace_Id(playerId, workspaceId);
        if (!belongsToWorkspace && isLegacyWorkspace(user)) {
            belongsToWorkspace = playerRepository.existsByIdAndWorkspaceIsNull(playerId);
        }
        if (belongsToWorkspace) {
            return hasWorkspaceWideVisibility(user)
                    || getAccessiblePlayerIds(authentication).contains(playerId);
        }
        Player ownPlayer = playerRepository.findById(playerId).orElse(null);
        if (ownPlayer == null) {
            return hasWorkspaceWideVisibility(user);
        }
        return ownPlayer != null
                && ownPlayer.getCreatedBy() != null
                && user.getId().equals(ownPlayer.getCreatedBy().getId())
                && wasCreatedDuringAdminPeriod(user, ownPlayer.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public void requireMatchAccess(
            Long matchId,
            Authentication authentication) {
        if (!canAccessMatch(matchId, authentication)) {
            throw new AccessDeniedException(
                    "This match is not part of your team or player history");
        }
    }

    @Transactional(readOnly = true)
    public void requireSeriesAccess(
            Long seriesId,
            Authentication authentication) {
        if (!canAccessSeries(seriesId, authentication)) {
            throw new AccessDeniedException(
                    "This series is not part of your team or player participation");
        }
    }

    @Transactional(readOnly = true)
    public void requirePlayerHistoryAccess(
            Long playerId,
            Authentication authentication) {
        if (!canAccessPlayerHistory(playerId, authentication)) {
            throw new AccessDeniedException(
                    "Players can only view their own match history");
        }
    }

    /**
     * A scoped user may select an award recipient only from a playing lineup
     * in a match the user is already allowed to access. This does not grant
     * general player-profile or career-history access.
     */
    @Transactional(readOnly = true)
    public boolean canAccessPlayerInMatches(
            Long playerId,
            Set<Long> accessibleMatchIds) {
        return playerId != null
                && accessibleMatchIds != null
                && !accessibleMatchIds.isEmpty()
                && matchLineupRepository.existsByMatch_IdInAndPlayer_IdAndPlayingTrue(
                        accessibleMatchIds,
                        playerId);
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessiblePlayerIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> playerIds = new LinkedHashSet<>();

        if (hasWorkspaceWideVisibility(user)) {
            Long workspaceId = workspaceId(user);
            if (workspaceId == null) {
                return playerIds;
            }
            (isLegacyWorkspace(user)
                    ? playerRepository.findByWorkspace_IdOrWorkspaceIsNull(workspaceId)
                    : playerRepository.findByWorkspace_Id(workspaceId))
                    .forEach(player -> playerIds.add(player.getId()));
            for (Player player : playerRepository.findByCreatedBy_Id(user.getId())) {
                if (wasCreatedDuringAdminPeriod(user, player.getCreatedAt())) {
                    playerIds.add(player.getId());
                }
            }
            return playerIds;
        }

        if (user.getRole() == UserRole.PLAYER) {
            playerRepository.findByUser(user)
                    .filter(player -> Boolean.TRUE.equals(player.getActive()))
                    .ifPresent(player -> playerIds.add(player.getId()));
        }

        for (Player player : playerRepository.findByCreatedBy_Id(user.getId())) {
            if (wasCreatedDuringAdminPeriod(user, player.getCreatedAt())) {
                playerIds.add(player.getId());
            }
        }
        return playerIds;
    }

    @Transactional(readOnly = true)
    public boolean canAccessPlayer(Long playerId, Authentication authentication) {
        return canAccessPlayerHistory(playerId, authentication);
    }

    @Transactional(readOnly = true)
    public void requirePlayerAccess(Long playerId, Authentication authentication) {
        if (!canAccessPlayer(playerId, authentication)) {
            throw new AccessDeniedException(
                    "You can only view your own player profile and players created during your Admin tenure");
        }
    }

    /**
     * PLAYER and VIEWER accounts remain record-scoped even during a standard
     * trial. The trial changes write permissions, not data visibility.
     */
    public boolean isPlayerDataRestricted(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        return (user.getRole() == UserRole.PLAYER || user.getRole() == UserRole.VIEWER)
                && !hasWorkspaceWideVisibility(user);
    }

    /**
     * All authenticated non-Super-Admin accounts are limited to their current
     * workspace. Permanent Admins can browse all records inside their
     * workspace. Standard-trial PLAYERS remain record-scoped; the trial grants
     * Admin-feature writes, not workspace-wide data visibility.
     */
    public boolean isWorkspaceScopedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return false;
        }
        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        return user != null && user.getRole() != UserRole.SUPER_ADMIN;
    }

    public boolean canAccessTeam(Long teamId, Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        if (user.getRole() == UserRole.SUPER_ADMIN) {
            return true;
        }
        Long workspaceId = workspaceId(user);
        boolean belongsToWorkspace = workspaceId != null
                && teamRepository.existsByIdAndWorkspace_Id(teamId, workspaceId);
        if (!belongsToWorkspace && isLegacyWorkspace(user)) {
            belongsToWorkspace = teamRepository.existsByIdAndWorkspaceIsNull(teamId);
        }
        if (belongsToWorkspace) {
            return hasWorkspaceWideVisibility(user)
                    || getAccessibleTeamIds(authentication).contains(teamId);
        }
        com.cricklocal.entity.Team ownTeam =
                teamRepository.findById(teamId).orElse(null);
        if (ownTeam == null) {
            return hasWorkspaceWideVisibility(user);
        }
        return ownTeam != null
                && ownTeam.getCreatedBy() != null
                && user.getId().equals(ownTeam.getCreatedBy().getId())
                && wasCreatedDuringAdminPeriod(user, ownTeam.getCreatedAt());
    }

    private boolean isLegacyWorkspace(User user) {
        return user != null
                && (Boolean.TRUE.equals(user.getDemoAccount())
                        || (user.getWorkspace() != null
                                && WorkspaceService.LEGACY_WORKSPACE_NAME.equals(
                                        user.getWorkspace().getName())));
    }

    /**
     * Workspace-wide browsing is reserved for permanent ADMIN and SUPER_ADMIN
     * accounts. A standard-trial PLAYER receives Admin-feature create/edit/delete
     * permissions from PermissionService, but still sees only their own player,
     * team, match history and records created during their trial.
     */
    private boolean hasWorkspaceWideVisibility(User user) {
        if (user == null) {
            return false;
        }
        return user.getRole() == UserRole.ADMIN
                || user.getRole() == UserRole.SUPER_ADMIN;
    }

    public Long getCurrentWorkspaceId(Authentication authentication) {
        return workspaceId(requireAuthenticatedUser(authentication));
    }

    /**
     * Publishing a public roster grants workspace-wide read access through a
     * share token, so only permanent workspace-wide roles may manage it.
     * Admin-feature trials for PLAYER accounts do not qualify.
     */
    public boolean canManageWorkspacePublicRoster(Authentication authentication) {
        return hasWorkspaceWideVisibility(requireAuthenticatedUser(authentication));
    }

    private Long workspaceId(User user) {
        return user == null || user.getWorkspace() == null
                ? null : user.getWorkspace().getId();
    }

    private boolean existsInWorkspaceForMatch(Long matchId, Long workspaceId) {
        return workspaceId != null
                && matchRepository.existsInWorkspace(matchId, workspaceId);
    }

    private boolean wasCreatedDuringAdminPeriod(User user, java.time.Instant createdAt) {
        if (user == null || createdAt == null) {
            return false;
        }

        if (adminRoleHistoryRepository.wasAdminAt(user.getId(), createdAt)) {
            return true;
        }

        // Records created while the initial 30-day Admin-feature trial was
        // active remain readable after the account returns to PLAYER view scope.
        if (user.getRole() == UserRole.PLAYER && user.getCreatedAt() != null) {
            java.time.Instant trialStartsAt = user.getCreatedAt();
            java.time.Instant trialExpiresAt = trialStartsAt.plus(
                    AdminAccessService.STANDARD_TRIAL_DAYS,
                    ChronoUnit.DAYS
            );

            return !createdAt.isBefore(trialStartsAt)
                    && createdAt.isBefore(trialExpiresAt);
        }

        return false;
    }

    private User requireAuthenticatedUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            throw new AccessDeniedException("Authentication is required");
        }

        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        if (user == null) {
            throw new AccessDeniedException("Authenticated user was not found");
        }
        if (user.getAccountStatus()
                    != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            throw new AccessDeniedException("Your CricketLocal account is inactive");
        }
        return user;
    }
}
