package com.cricklocal.config;

import com.cricklocal.entity.User;
import com.cricklocal.service.AuthenticationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DemoReadOnlyAuthorizationFilterTest {

    private final AuthenticationService authenticationService =
            mock(AuthenticationService.class);
    private final DemoReadOnlyAuthorizationFilter filter =
            new DemoReadOnlyAuthorizationFilter(authenticationService);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blocksWriteRequestsForDemoAccounts() throws Exception {
        OAuth2User principal = mock(OAuth2User.class);
        User demoUser = new User();
        demoUser.setDemoAccount(true);
        authenticate(principal);
        when(authenticationService.getUserForGoogleLogin(principal)).thenReturn(demoUser);

        MockHttpServletRequest request = request("POST", "/api/players");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void allowsReadRequestsForDemoAccounts() throws Exception {
        OAuth2User principal = mock(OAuth2User.class);
        User demoUser = new User();
        demoUser.setDemoAccount(true);
        authenticate(principal);
        when(authenticationService.getUserForGoogleLogin(principal)).thenReturn(demoUser);

        MockHttpServletRequest request = request("GET", "/api/teams");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void blocksUserManagementReadsForDemoAccounts() throws Exception {
        OAuth2User principal = mock(OAuth2User.class);
        User demoUser = new User();
        demoUser.setDemoAccount(true);
        authenticate(principal);
        when(authenticationService.getUserForGoogleLogin(principal)).thenReturn(demoUser);

        MockHttpServletRequest request = request("GET", "/api/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksUserPermissionReadsForDemoAccounts() throws Exception {
        OAuth2User principal = mock(OAuth2User.class);
        User demoUser = new User();
        demoUser.setDemoAccount(true);
        authenticate(principal);

        when(authenticationService.getUserForGoogleLogin(principal))
                .thenReturn(demoUser);

        MockHttpServletRequest request =
                request("GET", "/api/admin/permissions/users");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    private void authenticate(OAuth2User principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        "demo",
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }

    @Test
    void blocksRequestsWhenAuthenticatedAccountCannotBeResolved() throws Exception {
        OAuth2User principal = mock(OAuth2User.class);
        authenticate(principal);

        when(authenticationService.getUserForGoogleLogin(principal))
                .thenReturn(null);

        MockHttpServletRequest request = request("GET", "/api/teams");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }
}