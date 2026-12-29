package com.cricklocal.config;

import com.cricklocal.entity.User;
import com.cricklocal.service.AuthenticationService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Public demo sessions can inspect the Super Admin workspace but cannot mutate
 * live data or access account, permission, or player-registration management.
 */
public class DemoReadOnlyAuthorizationFilter extends OncePerRequestFilter {

    private static final String READ_ONLY_MESSAGE =
            "Public demo access is read-only. Changes to live cricket data are disabled.";

    private final AuthenticationService authenticationService;

    public DemoReadOnlyAuthorizationFilter(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getServletPath();
        String method = request.getMethod();

        if (!path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        // Visitors must be able to enter the demo again and end the shared session.
        if ("/api/demo/login".equals(path)
                || "/logout".equals(path)
                || "OPTIONS".equalsIgnoreCase(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Do not fail open if the current account cannot be resolved.
        User user = authenticationService.getUserForGoogleLogin(oauth2User);

        if (user == null) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setCharacterEncoding("UTF-8");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(
                    "{\"message\":\"Authenticated account could not be resolved.\"}");
            return;
        }

        if (!Boolean.TRUE.equals(user.getDemoAccount())) {
            filterChain.doFilter(request, response);
            return;
        }

        if (isRestrictedManagementPath(path) || !isReadMethod(method)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setCharacterEncoding("UTF-8");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(
                    "{\"message\":\"" + READ_ONLY_MESSAGE + "\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isReadMethod(String method) {
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
    }

    private boolean isRestrictedManagementPath(String path) {
        return path.equals("/api/admin")
                || path.startsWith("/api/admin/")
                || path.equals("/api/players/registrations")
                || path.startsWith("/api/players/registrations/");
    }
}