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
import com.cricklocal.service.AdminAccessService;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Set;
import java.time.temporal.ChronoUnit;

@Service("playerDataScopeService")
public class PlayerDataScopeService {

    private final AuthenticationService authenticationService;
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

    @Transactional(readOnly = true)
    public boolean isReadOnlyScopedUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            return false;
        }
        User user = authenticationService.getUserForGoogleLogin(oauth2User);
        if (user == null
                || (user.getRole() != UserRole.PLAYER && user.getRole() != UserRole.VIEWER)
                || user.getAccountStatus() != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            return false;
        }

        // Active standard-trial PLAYERs receive Admin-level data visibility.
        // After the 30-day trial, normal player/viewer scoping is restored.
        return !(user.getRole() == UserRole.PLAYER
                && adminAccessService.hasActiveStandardTrial(user));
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

        if (user.getRole() == UserRole.PLAYER) {
            Player player = requireCurrentPlayer(authentication);
            for (TeamPlayer membership :
                    teamPlayerRepository.findByPlayerAndActiveTrue(player)) {
                if (Boolean.TRUE.equals(membership.getTeam().getActive())) {
                    teamIds.add(membership.getTeam().getId());
                }
            }
        }

        // A former Admin/Viewer can see teams created during their Admin tenure.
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
        if (isReadOnlyScopedUser(authentication)
                && !getAccessibleTeamIds(authentication).contains(teamId)) {
            throw new AccessDeniedException("This team is not in your permitted read-only records");
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleMatchIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> matchIds = new LinkedHashSet<>();

        if (user.getRole() == UserRole.PLAYER) {
            Player player = requireCurrentPlayer(authentication);

            // Fixtures for every team the player currently belongs to.
            for (Match match : matchRepository.findMatchesForActivePlayerTeams(player)) {
                matchIds.add(match.getId());
            }

            // Preserve access to historical matches in which the player appeared.
            matchLineupRepository.findPlayerMatchHistory(player)
                    .forEach(lineup -> matchIds.add(lineup.getMatch().getId()));
        }

        // Keep all records created by this user while they held Admin privileges.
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

        if (user.getRole() == UserRole.PLAYER) {
            Player player = requireCurrentPlayer(authentication);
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

        // Series created by the user during an Admin period remain readable.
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
        if (!isReadOnlyScopedUser(authentication)) {
            return true;
        }
        return getAccessibleMatchIds(authentication).contains(matchId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessSeries(
            Long seriesId,
            Authentication authentication) {
        if (!isReadOnlyScopedUser(authentication)) {
            return true;
        }
        return getAccessibleSeriesIds(authentication).contains(seriesId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessInnings(
            Long inningsId,
            Authentication authentication) {
        if (!isReadOnlyScopedUser(authentication)) {
            return false;
        }

        Long matchId = inningsRepository.findMatchIdById(inningsId)
                .orElse(null);

        return matchId != null && getAccessibleMatchIds(authentication).contains(matchId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessPlayerHistory(
            Long playerId,
            Authentication authentication) {
        if (!isReadOnlyScopedUser(authentication)) {
            return true;
        }
        return getAccessiblePlayerIds(authentication).contains(playerId);
    }

    @Transactional(readOnly = true)
    public void requireMatchAccess(
            Long matchId,
            Authentication authentication) {
        if (isReadOnlyScopedUser(authentication) && !canAccessMatch(matchId, authentication)) {
            throw new AccessDeniedException(
                    "This match is not part of your team or player history");
        }
    }

    @Transactional(readOnly = true)
    public void requireSeriesAccess(
            Long seriesId,
            Authentication authentication) {
        if (isReadOnlyScopedUser(authentication) && !canAccessSeries(seriesId, authentication)) {
            throw new AccessDeniedException(
                    "This series is not part of your team or player participation");
        }
    }

    @Transactional(readOnly = true)
    public void requirePlayerHistoryAccess(
            Long playerId,
            Authentication authentication) {
        if (isReadOnlyScopedUser(authentication) && !canAccessPlayerHistory(playerId, authentication)) {
            throw new AccessDeniedException(
                    "Players can only view their own match history");
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessiblePlayerIds(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        Set<Long> playerIds = new LinkedHashSet<>();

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
        return !isReadOnlyScopedUser(authentication)
                || getAccessiblePlayerIds(authentication).contains(playerId);
    }

    @Transactional(readOnly = true)
    public void requirePlayerAccess(Long playerId, Authentication authentication) {
        if (!canAccessPlayer(playerId, authentication)) {
            throw new AccessDeniedException(
                    "You can only view your own player profile and players created during your Admin tenure");
        }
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
