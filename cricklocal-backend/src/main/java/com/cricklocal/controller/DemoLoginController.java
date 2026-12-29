package com.cricklocal.controller;

import com.cricklocal.config.DemoAccountInitializer;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAuthentication;
import com.cricklocal.enums.AuthenticationProvider;
import com.cricklocal.repository.UserAuthenticationRepository;
import com.cricklocal.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@ConditionalOnProperty(prefix = "app.demo", name = "enabled", havingValue = "true")
public class DemoLoginController {

    private final UserRepository userRepository;
    private final UserAuthenticationRepository userAuthenticationRepository;
    private final HttpSessionSecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public DemoLoginController(
            UserRepository userRepository,
            UserAuthenticationRepository userAuthenticationRepository) {
        this.userRepository = userRepository;
        this.userAuthenticationRepository = userAuthenticationRepository;
    }

    @PostMapping("/api/demo/login")
    @Transactional
    public ResponseEntity<Void> login(
            @RequestBody(required = false) Map<String, Object> requestBody,
            HttpServletRequest request,
            HttpServletResponse response) {
        User user = userRepository.findByEmail(DemoAccountInitializer.DEMO_EMAIL)
                .orElseThrow(() -> new IllegalStateException(
                        "The demo account is not initialized. Restart the backend after enabling demo mode."));

        if (!Boolean.TRUE.equals(user.getDemoAccount())
                || !Boolean.TRUE.equals(user.getActive())) {
            return ResponseEntity.notFound().build();
        }

        UserAuthentication userAuthentication = userAuthenticationRepository
                .findByProviderAndProviderUserId(
                        AuthenticationProvider.GOOGLE,
                        DemoAccountInitializer.DEMO_PROVIDER_USER_ID)
                .filter(link -> link.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalStateException(
                        "The demo authentication identity is not initialized."));

        userAuthentication.setLastLoginAt(Instant.now());
        userAuthenticationRepository.save(userAuthentication);

        Map<String, Object> attributes = Map.of(
                "sub", DemoAccountInitializer.DEMO_PROVIDER_USER_ID,
                "email", DemoAccountInitializer.DEMO_EMAIL,
                "name", DemoAccountInitializer.DEMO_DISPLAY_NAME,
                "email_verified", true
        );
        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                attributes,
                "sub"
        );
        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(
                principal,
                principal.getAuthorities(),
                "google"
        );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return ResponseEntity.noContent().build();
    }
}
