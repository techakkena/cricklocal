package com.cricklocal.config;

import com.cricklocal.service.AccountStatusService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class AccountStatusAuthorizationFilter extends OncePerRequestFilter {

    private final AccountStatusService accountStatusService;
    private final CurrentAuditorContext currentAuditorContext;

    public AccountStatusAuthorizationFilter(
            AccountStatusService accountStatusService,
            CurrentAuditorContext currentAuditorContext) {
        this.accountStatusService = accountStatusService;
        this.currentAuditorContext = currentAuditorContext;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // Prevent a previous request on this servlet thread from leaking
        // its auditor identity into the current request.
        currentAuditorContext.clear();

        try {
            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();

            if (authentication != null
                    && authentication.isAuthenticated()
                    && authentication.getPrincipal() instanceof OAuth2User oauth2User) {

                String providerUserId =
                        oauth2User.getAttribute("sub");

                if (providerUserId != null && !providerUserId.isBlank()) {
                    AccountStatusService.AccountStatusSnapshot status =
                            accountStatusService.getStatus(providerUserId)
                                    .orElse(null);

                    if (status != null && status.blocked()) {
                        SecurityContextHolder.clearContext();

                        response.sendError(
                                HttpServletResponse.SC_FORBIDDEN,
                                "CricketLocal user account is blocked"
                        );

                        return;
                    }

                    if (status != null) {
                        // Resolve the user in a short read-only transaction
                        // before controller writes begin. AuditorAware later
                        // obtains a lazy reference by ID and performs no query.
                        currentAuditorContext.setCurrentUserId(status.userId());
                    }
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            currentAuditorContext.clear();
        }
    }
}
