package com.cricklocal.service;

import com.cricklocal.entity.Player;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.entity.Workspace;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.UserRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkspaceServiceTest {

    @Test
    void createsAndAssignsPersonalWorkspaceForIndependentUser() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        PlayerRepository players = mock(PlayerRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        when(workspaces.save(any(Workspace.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        WorkspaceService service =
                new WorkspaceService(workspaces, users, players, jdbcTemplate);

        User user = new User();
        user.setDisplayName("New Player");
        user.setEmail("new.player@gmail.com");

        Workspace created = service.createPersonalWorkspace(user);

        assertSame(created, user.getWorkspace());
        assertEquals("New Player's Workspace", created.getName());
        assertEquals(true, created.getPersonal());
        verify(users).save(user);
    }

    @Test
    void preservesAnExistingPersonalWorkspace() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        PlayerRepository players = mock(PlayerRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        Workspace existing = new Workspace();

        WorkspaceService service =
                new WorkspaceService(workspaces, users, players, jdbcTemplate);

        User user = new User();
        user.setWorkspace(existing);

        Workspace result = service.createPersonalWorkspace(user);

        assertSame(existing, result);
        verify(workspaces, never()).save(any(Workspace.class));
        verify(users, never()).save(user);
    }

    @Test
    void assignsLegacyWorkspaceToUnlinkedAdminAccount() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        PlayerRepository players = mock(PlayerRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        Workspace legacy = new Workspace();
        legacy.setName(WorkspaceService.LEGACY_WORKSPACE_NAME);
        legacy.setPersonal(false);
        when(workspaces.findFirstByName(WorkspaceService.LEGACY_WORKSPACE_NAME))
                .thenReturn(Optional.of(legacy));

        WorkspaceService service =
                new WorkspaceService(workspaces, users, players, jdbcTemplate);

        User admin = new User();
        admin.setRole(UserRole.ADMIN);

        Workspace assigned = service.ensureDefaultWorkspaceForUser(admin);

        assertSame(legacy, assigned);
        assertSame(legacy, admin.getWorkspace());
        verify(users).save(admin);
    }

    @Test
    void movesUnlinkedPlayerOutOfLegacyWorkspaceButKeepsInvitedPlayerWithTheirClub() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        PlayerRepository players = mock(PlayerRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        Workspace legacy = new Workspace();
        legacy.setName(WorkspaceService.LEGACY_WORKSPACE_NAME);
        legacy.setPersonal(false);
        when(workspaces.findFirstByName(WorkspaceService.LEGACY_WORKSPACE_NAME))
                .thenReturn(Optional.of(legacy));
        when(workspaces.save(any(Workspace.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User superAdmin = new User();
        superAdmin.setRole(UserRole.SUPER_ADMIN);
        superAdmin.setDisplayName("Club Owner");

        User independentPlayer = new User();
        independentPlayer.setRole(UserRole.PLAYER);
        independentPlayer.setDisplayName("Independent Player");
        independentPlayer.setWorkspace(legacy);

        User invitedPlayerUser = new User();
        invitedPlayerUser.setRole(UserRole.PLAYER);
        invitedPlayerUser.setDisplayName("Invited Player");

        Player invitedPlayerRecord = new Player();
        invitedPlayerRecord.setWorkspace(legacy);
        invitedPlayerRecord.setUser(invitedPlayerUser);

        when(users.findAll()).thenReturn(
                List.of(superAdmin, independentPlayer, invitedPlayerUser));
        when(players.findByUser(invitedPlayerUser))
                .thenReturn(Optional.of(invitedPlayerRecord));

        WorkspaceService service =
                new WorkspaceService(workspaces, users, players, jdbcTemplate);

        service.backfillExistingUsersIntoLegacyWorkspace();

        assertSame(legacy, superAdmin.getWorkspace());
        assertSame(legacy, invitedPlayerUser.getWorkspace());
        assertEquals(true, independentPlayer.getWorkspace().getPersonal());
        org.junit.jupiter.api.Assertions.assertNotSame(
                legacy, independentPlayer.getWorkspace());
        assertEquals("Independent Player's Workspace",
                independentPlayer.getWorkspace().getName());
        verify(users).saveAll(any());
        verify(users).flush();
    }

    @Test
    void linksInvitedUserToTheTargetClubWorkspace() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        PlayerRepository players = mock(PlayerRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        WorkspaceService service =
                new WorkspaceService(workspaces, users, players, jdbcTemplate);

        User user = new User();
        Workspace clubWorkspace = new Workspace();

        service.linkUserToWorkspace(user, clubWorkspace);

        assertSame(clubWorkspace, user.getWorkspace());
        verify(users).save(user);
    }
}
