package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAuthentication;
import com.cricklocal.entity.Workspace;
import com.cricklocal.enums.AuthenticationProvider;
import com.cricklocal.repository.UserAuthenticationRepository;
import com.cricklocal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceWorkspaceTest {

    @Test
    void existingEmailAccountWithoutWorkspaceGetsPrivateWorkspaceOnGoogleLogin() {
        UserRepository users = mock(UserRepository.class);
        UserAuthenticationRepository authentications =
                mock(UserAuthenticationRepository.class);
        WorkspaceService workspaces = mock(WorkspaceService.class);

        User user = new User();
        user.setDisplayName("Independent Player");
        user.setEmail("independent@gmail.com");

        when(authentications.findByProviderAndProviderUserId(
                AuthenticationProvider.GOOGLE, "google-sub"))
                .thenReturn(Optional.empty());
        when(users.findByEmail("independent@gmail.com"))
                .thenReturn(Optional.of(user));

        Workspace personal = new Workspace();
        personal.setPersonal(true);
        doAnswer(invocation -> {
            user.setWorkspace(personal);
            return personal;
        }).when(workspaces).createPersonalWorkspace(user);

        AuthenticationService service =
                new AuthenticationService(users, authentications, workspaces);

        User result = service.processGoogleLogin(googleUser());

        assertSame(user, result);
        assertSame(personal, result.getWorkspace());
        assertTrue(result.getWorkspace().getPersonal());
        verify(workspaces).createPersonalWorkspace(user);
    }

    @Test
    void authenticatedAccountMissingWorkspaceGetsPrivateWorkspaceNotLegacyWorkspace() {
        UserRepository users = mock(UserRepository.class);
        UserAuthenticationRepository authentications =
                mock(UserAuthenticationRepository.class);
        WorkspaceService workspaces = mock(WorkspaceService.class);

        User user = new User();
        UserAuthentication identity = new UserAuthentication();
        identity.setUser(user);
        identity.setProvider(AuthenticationProvider.GOOGLE);
        identity.setProviderUserId("google-sub");

        when(authentications.findByProviderAndProviderUserId(
                AuthenticationProvider.GOOGLE, "google-sub"))
                .thenReturn(Optional.of(identity));

        Workspace personal = new Workspace();
        personal.setPersonal(true);
        doAnswer(invocation -> {
            user.setWorkspace(personal);
            return personal;
        }).when(workspaces).createPersonalWorkspace(user);

        AuthenticationService service =
                new AuthenticationService(users, authentications, workspaces);

        User result = service.getUserForGoogleLogin(googleUser());

        assertSame(user, result);
        assertSame(personal, result.getWorkspace());
        verify(workspaces).createPersonalWorkspace(user);
    }

    private OAuth2User googleUser() {
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "sub", "google-sub",
                        "email", "independent@gmail.com",
                        "name", "Independent Player",
                        "email_verified", true
                ),
                "sub"
        );
    }
}
