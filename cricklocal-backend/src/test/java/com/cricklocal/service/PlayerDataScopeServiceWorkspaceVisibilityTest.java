package com.cricklocal.service;

import com.cricklocal.entity.Player;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.repository.AdminRoleHistoryRepository;
import com.cricklocal.repository.InningsRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.SeriesParticipationRepository;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlayerDataScopeServiceWorkspaceVisibilityTest {

    @Test
    void activeStandardTrialPlayerSeesOnlyTheirTeamRecordsNotWholeWorkspace() {
        AuthenticationService authenticationService =
                mock(AuthenticationService.class);
        AdminAccessService adminAccessService = mock(AdminAccessService.class);
        PlayerRepository playerRepository = mock(PlayerRepository.class);
        TeamPlayerRepository teamPlayerRepository =
                mock(TeamPlayerRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);
        MatchLineupRepository matchLineupRepository =
                mock(MatchLineupRepository.class);
        SeriesTeamRepository seriesTeamRepository =
                mock(SeriesTeamRepository.class);
        SeriesParticipationRepository seriesParticipationRepository =
                mock(SeriesParticipationRepository.class);
        InningsRepository inningsRepository = mock(InningsRepository.class);
        AdminRoleHistoryRepository adminRoleHistoryRepository =
                mock(AdminRoleHistoryRepository.class);
        TeamRepository teamRepository = mock(TeamRepository.class);
        SeriesRepository seriesRepository = mock(SeriesRepository.class);

        PlayerDataScopeService scopeService = new PlayerDataScopeService(
                authenticationService,
                adminAccessService,
                playerRepository,
                teamPlayerRepository,
                matchRepository,
                matchLineupRepository,
                seriesTeamRepository,
                seriesParticipationRepository,
                inningsRepository,
                adminRoleHistoryRepository,
                teamRepository,
                seriesRepository
        );

        Authentication authentication = mock(Authentication.class);
        OAuth2User principal = mock(OAuth2User.class);
        User user = mock(User.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(principal);
        when(authenticationService.getUserForGoogleLogin(principal))
                .thenReturn(user);
        when(user.getRole()).thenReturn(UserRole.PLAYER);
        when(user.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(user.getActive()).thenReturn(true);
        when(user.getId()).thenReturn(73L);
        when(adminAccessService.hasActiveStandardTrial(user)).thenReturn(true);

        Player currentPlayer = mock(Player.class);
        when(currentPlayer.getActive()).thenReturn(true);
        when(playerRepository.findByUser(user))
                .thenReturn(Optional.of(currentPlayer));

        Team relatedTeam = mock(Team.class);
        when(relatedTeam.getActive()).thenReturn(true);
        when(relatedTeam.getId()).thenReturn(501L);

        TeamPlayer membership = mock(TeamPlayer.class);
        when(membership.getTeam()).thenReturn(relatedTeam);
        when(teamPlayerRepository.findByPlayerAndActiveTrue(currentPlayer))
                .thenReturn(List.of(membership));
        when(teamRepository.findByCreatedBy_Id(73L)).thenReturn(List.of());

        // The user has the 30-day Admin-feature trial, but the trial must not
        // grant workspace-wide visibility to records created by Super Admin.

        Set<Long> accessibleTeamIds =
                scopeService.getAccessibleTeamIds(authentication);

        assertEquals(Set.of(501L), accessibleTeamIds);
        assertTrue(scopeService.isPlayerDataRestricted(authentication));
        verify(teamRepository, never()).findByWorkspace_Id(org.mockito.ArgumentMatchers.anyLong());
    }
}
