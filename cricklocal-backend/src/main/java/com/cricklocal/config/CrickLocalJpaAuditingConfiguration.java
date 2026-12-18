package com.cricklocal.config;

import com.cricklocal.entity.User;
import com.cricklocal.service.AuthenticationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "crickLocalAuditorAware")
public class CrickLocalJpaAuditingConfiguration {

    @Bean
    AuditorAware<User> crickLocalAuditorAware(
            AuthenticationService authenticationService) {
        return () -> {
            Authentication authentication =
                    SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null
                    || !authentication.isAuthenticated()
                    || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
                return Optional.empty();
            }

            try {
                return Optional.ofNullable(
                        authenticationService.getUserForGoogleLogin(oauth2User));
            } catch (RuntimeException ignored) {
                return Optional.empty();
            }
        };
    }
}
