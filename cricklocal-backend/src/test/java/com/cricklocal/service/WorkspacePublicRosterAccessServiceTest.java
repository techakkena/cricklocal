package com.cricklocal.service;

import com.cricklocal.dto.PublicRosterAccessResponse;
import com.cricklocal.dto.PublicWorkspaceRosterResponse;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.entity.Workspace;
import com.cricklocal.entity.WorkspacePublicRosterAccess;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.WorkspacePublicRosterAccessRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkspacePublicRosterAccessServiceTest {

    @Test
    void returnsInactiveStateWhenWorkspaceHasNoPublicLink() {
        Fixture fixture = new Fixture();
        when(fixture.accessRepository.findByWorkspace_Id(24L))
                .thenReturn(Optional.empty());

        PublicRosterAccessResponse response =
                fixture.service.getCurrentAccess(fixture.authentication);

        assertFalse(response.active());
        assertNull(response.accessToken());
        assertNull(response.createdAt());
        verify(fixture.scopeService)
                .getCurrentWorkspaceId(fixture.authentication);
    }

    @Test
    void generatesSecureLinkForCurrentWorkspace() {
        Fixture fixture = new Fixture();
        when(fixture.accessRepository.findByWorkspace_Id(24L))
                .thenReturn(Optional.empty());
        when(fixture.accessRepository.save(any(WorkspacePublicRosterAccess.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PublicRosterAccessResponse response =
                fixture.service.generateCurrentAccess(fixture.authentication);

        assertTrue(response.active());
        assertNotNull(response.accessToken());
        assertEquals(64, response.accessToken().length());
        assertTrue(response.accessToken().matches("[0-9a-f]{64}"));
        verify(fixture.accessRepository).save(any(WorkspacePublicRosterAccess.class));
    }

    @Test
    void revokesCurrentWorkspaceLink() {
        Fixture fixture = new Fixture();
        WorkspacePublicRosterAccess access = new WorkspacePublicRosterAccess();
        access.setWorkspace(fixture.workspace);
        access.setAccessToken("existing-token");
        access.setActive(true);

        when(fixture.accessRepository.findByWorkspace_Id(24L))
                .thenReturn(Optional.of(access));

        fixture.service.revokeCurrentAccess(fixture.authentication);

        assertFalse(access.isActive());
        assertNotNull(access.getRevokedAt());
        verify(fixture.accessRepository).save(access);
    }

    @Test
    void createsANewTokenWhenARevokedLinkIsReactivated() {
        Fixture fixture = new Fixture();
        WorkspacePublicRosterAccess access = new WorkspacePublicRosterAccess();
        access.setWorkspace(fixture.workspace);
        access.setAccessToken("previous-token");
        access.setActive(false);

        when(fixture.accessRepository.findByWorkspace_Id(24L))
                .thenReturn(Optional.of(access));
        when(fixture.accessRepository.save(any(WorkspacePublicRosterAccess.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PublicRosterAccessResponse response =
                fixture.service.generateCurrentAccess(fixture.authentication);

        assertTrue(response.active());
        assertNotNull(response.accessToken());
        assertNotEquals("previous-token", response.accessToken());
        assertEquals(64, response.accessToken().length());
    }

    @Test
    void playerWithoutWorkspaceWideVisibilityCannotManagePublicRosterLink() {
        Fixture fixture = new Fixture();
        when(fixture.scopeService.canManageWorkspacePublicRoster(fixture.authentication))
                .thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> fixture.service.generateCurrentAccess(fixture.authentication));
    }

    @Test
    void publicRosterReadsOnlyTeamsInTheTokenWorkspaceAndReturnsSafeSquadFields() {
        Fixture fixture = new Fixture();

        Team team = mock(Team.class);
        when(team.getId()).thenReturn(71L);
        when(team.getName()).thenReturn("CMR Royals");
        when(team.getShortName()).thenReturn("ROYALS");
        when(team.getCity()).thenReturn("Vizianagaram");
        when(team.getActive()).thenReturn(true);

        TeamPlayer captain = mock(TeamPlayer.class);
        when(captain.getId()).thenReturn(82L);
        when(team.getCaptain()).thenReturn(captain);

        Player player = mock(Player.class);
        when(player.getId()).thenReturn(93L);
        when(player.getDisplayName()).thenReturn("Sample Player");

        TeamPlayer rosterPlayer = mock(TeamPlayer.class);
        when(rosterPlayer.getId()).thenReturn(82L);
        when(rosterPlayer.getTeam()).thenReturn(team);
        when(rosterPlayer.getPlayer()).thenReturn(player);
        when(rosterPlayer.getJerseyNumber()).thenReturn(7);

        WorkspacePublicRosterAccess access = new WorkspacePublicRosterAccess();
        access.setWorkspace(fixture.workspace);
        access.setAccessToken("valid-public-token");
        access.setActive(true);

        when(fixture.accessRepository.findByAccessTokenAndActiveTrue("valid-public-token"))
                .thenReturn(Optional.of(access));
        when(fixture.teamRepository.findByWorkspace_Id(24L))
                .thenReturn(List.of(team));
        when(fixture.teamPlayerRepository.findActivePublicRosterByTeamId(71L))
                .thenReturn(List.of(rosterPlayer));

        PublicWorkspaceRosterResponse response =
                fixture.service.getPublicRoster("valid-public-token");

        assertEquals("Test Workspace", response.workspaceName());
        assertEquals(1, response.teams().size());
        assertEquals("CMR Royals", response.teams().get(0).teamName());
        assertEquals(1, response.teams().get(0).players().size());
        assertEquals("Sample Player",
                response.teams().get(0).players().get(0).displayName());
        assertEquals(7,
                response.teams().get(0).players().get(0).jerseyNumber());
        assertTrue(response.teams().get(0).players().get(0).captain());
        verify(fixture.teamRepository).findByWorkspace_Id(24L);
    }

    private static final class Fixture {
        private final Authentication authentication = mock(Authentication.class);
        private final Workspace workspace = mock(Workspace.class);
        private final PlayerDataScopeService scopeService =
                mock(PlayerDataScopeService.class);
        private final WorkspaceRepository workspaceRepository =
                mock(WorkspaceRepository.class);
        private final WorkspacePublicRosterAccessRepository accessRepository =
                mock(WorkspacePublicRosterAccessRepository.class);
        private final TeamRepository teamRepository = mock(TeamRepository.class);
        private final TeamPlayerRepository teamPlayerRepository =
                mock(TeamPlayerRepository.class);
        private final WorkspacePublicRosterAccessService service;

        private Fixture() {
            when(scopeService.canManageWorkspacePublicRoster(authentication)).thenReturn(true);
            when(workspace.getId()).thenReturn(24L);
            when(workspace.getName()).thenReturn("Test Workspace");
            when(scopeService.getCurrentWorkspaceId(authentication)).thenReturn(24L);
            when(workspaceRepository.findById(24L))
                    .thenReturn(Optional.of(workspace));

            service = new WorkspacePublicRosterAccessService(
                    scopeService,
                    workspaceRepository,
                    accessRepository,
                    teamRepository,
                    teamPlayerRepository);
        }
    }
}
