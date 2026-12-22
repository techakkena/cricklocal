package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.Workspace;
import com.cricklocal.repository.UserRepository;
import com.cricklocal.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        when(workspaces.save(any(Workspace.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        WorkspaceService service =
                new WorkspaceService(workspaces, users, jdbcTemplate);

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
    void doesNotReplaceAnExistingWorkspaceWhenCreatingPersonalWorkspace() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        Workspace existing = new Workspace();

        WorkspaceService service =
                new WorkspaceService(workspaces, users, jdbcTemplate);

        User user = new User();
        user.setWorkspace(existing);

        Workspace result = service.createPersonalWorkspace(user);

        assertSame(existing, result);
        verify(workspaces, never()).save(any(Workspace.class));
        verify(users, never()).save(user);
    }

    @Test
    void linksInvitedUserToTheTargetClubWorkspace() {
        WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
        UserRepository users = mock(UserRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        WorkspaceService service =
                new WorkspaceService(workspaces, users, jdbcTemplate);

        User user = new User();
        Workspace clubWorkspace = new Workspace();

        service.linkUserToWorkspace(user, clubWorkspace);

        assertSame(clubWorkspace, user.getWorkspace());
        verify(users).save(user);
    }
}
