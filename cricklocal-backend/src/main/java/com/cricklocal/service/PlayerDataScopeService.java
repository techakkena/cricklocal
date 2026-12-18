package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.SeriesParticipation;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.InningsRepository;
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

@Service("playerDataScopeService")
public class PlayerDataScopeService {

    private final AuthenticationService authenticationService;
    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final MatchRepository matchRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesParticipationRepository seriesParticipationRepository;
    private final InningsRepository inningsRepository;

    public PlayerDataScopeService(
            AuthenticationService authenticationService,
            PlayerRepository playerRepository,
            TeamPlayerRepository teamPlayerRepository,
            MatchRepository matchRepository,
            MatchLineupRepository matchLineupRepository,
            SeriesTeamRepository seriesTeamRepository,
            SeriesParticipationRepository seriesParticipationRepository,
            InningsRepository inningsRepository) {
        this.authenticationService = authenticationService;
        this.playerRepository = playerRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.matchRepository = matchRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.seriesParticipationRepository = seriesParticipationRepository;
        this.inningsRepository = inningsRepository;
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
        Player player = requireCurrentPlayer(authentication);
        Set<Long> teamIds = new LinkedHashSet<>();

        for (TeamPlayer membership :
                teamPlayerRepository.findByPlayerAndActiveTrue(player)) {
            if (Boolean.TRUE.equals(membership.getTeam().getActive())) {
                teamIds.add(membership.getTeam().getId());
            }
        }

        return teamIds;
    }

    @Transactional(readOnly = true)
    public void requireTeamAccess(
            Long teamId,
            Authentication authentication) {
        if (isPlayer(authentication)
                && !getAccessibleTeamIds(authentication).contains(teamId)) {
            throw new AccessDeniedException(
                    "This team is not linked to your player profile");
        }
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleMatchIds(Authentication authentication) {
        Player player = requireCurrentPlayer(authentication);
        Set<Long> matchIds = new LinkedHashSet<>();

        // Fixtures for every team the player currently belongs to.
        for (Match match : matchRepository.findMatchesForActivePlayerTeams(player)) {
            matchIds.add(match.getId());
        }

        // Preserve access to historical matches in which the player appeared,
        // even after they have left a team roster.
        matchLineupRepository.findPlayerMatchHistory(player)
                .forEach(lineup -> matchIds.add(lineup.getMatch().getId()));

        return matchIds;
    }

    @Transactional(readOnly = true)
    public Set<Long> getAccessibleSeriesIds(Authentication authentication) {
        Player player = requireCurrentPlayer(authentication);
        Set<Long> teamIds = getAccessibleTeamIds(authentication);
        Set<Long> seriesIds = new LinkedHashSet<>();

        if (!teamIds.isEmpty()) {
            for (SeriesTeam membership :
                    seriesTeamRepository.findByTeam_IdIn(teamIds)) {
                seriesIds.add(membership.getSeries().getId());
            }
        }

        for (SeriesParticipation participation :
                seriesParticipationRepository.findByPlayerAndActiveTrue(player)) {
            seriesIds.add(participation.getSeries().getId());
        }

        // Preserve access to competitions where the player personally appeared,
        // even if the player has since left that team's active roster.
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
        if (!isPlayer(authentication)) {
            return true;
        }
        return getAccessibleMatchIds(authentication).contains(matchId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessSeries(
            Long seriesId,
            Authentication authentication) {
        if (!isPlayer(authentication)) {
            return true;
        }
        return getAccessibleSeriesIds(authentication).contains(seriesId);
    }

    @Transactional(readOnly = true)
    public boolean canAccessInnings(
            Long inningsId,
            Authentication authentication) {
        if (!isPlayer(authentication)) {
            return false;
        }

        Long matchId = inningsRepository.findMatchIdById(inningsId)
                .orElse(null);

        return matchId != null && canAccessMatch(matchId, authentication);
    }

    @Transactional(readOnly = true)
    public boolean canAccessPlayerHistory(
            Long playerId,
            Authentication authentication) {
        if (!isPlayer(authentication)) {
            return true;
        }

        return requireCurrentPlayer(authentication).getId().equals(playerId);
    }

    @Transactional(readOnly = true)
    public void requireMatchAccess(
            Long matchId,
            Authentication authentication) {
        if (isPlayer(authentication) && !canAccessMatch(matchId, authentication)) {
            throw new AccessDeniedException(
                    "This match is not part of your team or player history");
        }
    }

    @Transactional(readOnly = true)
    public void requireSeriesAccess(
            Long seriesId,
            Authentication authentication) {
        if (isPlayer(authentication) && !canAccessSeries(seriesId, authentication)) {
            throw new AccessDeniedException(
                    "This series is not part of your team or player participation");
        }
    }

    @Transactional(readOnly = true)
    public void requirePlayerHistoryAccess(
            Long playerId,
            Authentication authentication) {
        if (isPlayer(authentication) && !canAccessPlayerHistory(playerId, authentication)) {
            throw new AccessDeniedException(
                    "Players can only view their own match history");
        }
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
