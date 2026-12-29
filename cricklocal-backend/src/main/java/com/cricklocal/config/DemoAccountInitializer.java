package com.cricklocal.config;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserAuthentication;
import com.cricklocal.entity.UserRole;
import com.cricklocal.enums.AuthenticationProvider;
import com.cricklocal.repository.UserAuthenticationRepository;
import com.cricklocal.repository.UserRepository;
import com.cricklocal.service.WorkspaceService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "app.demo", name = "enabled", havingValue = "true")
public class DemoAccountInitializer implements ApplicationRunner {

    public static final String DEMO_EMAIL = "demo@cricklocal.app";
    public static final String DEMO_PROVIDER_USER_ID = "cricklocal-public-demo-account";
    public static final String DEMO_DISPLAY_NAME = "CricketLocal Demo Admin";

    private final UserRepository userRepository;
    private final UserAuthenticationRepository userAuthenticationRepository;
    private final WorkspaceService workspaceService;

    public DemoAccountInitializer(
            UserRepository userRepository,
            UserAuthenticationRepository userAuthenticationRepository,
            WorkspaceService workspaceService) {
        this.userRepository = userRepository;
        this.userAuthenticationRepository = userAuthenticationRepository;
        this.workspaceService = workspaceService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User user = userRepository.findByEmail(DEMO_EMAIL).orElseGet(User::new);
        if (user.getId() != null && !Boolean.TRUE.equals(user.getDemoAccount())) {
            throw new IllegalStateException(
                    "The configured public demo email is already used by a non-demo account.");
        }

        user.setEmail(DEMO_EMAIL);
        user.setDisplayName(DEMO_DISPLAY_NAME);
        user.setRole(UserRole.ADMIN);
        user.setDemoAccount(true);
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);
        user = userRepository.save(user);

        workspaceService.linkUserToWorkspace(
                user,
                workspaceService.getOrCreateDemoWorkspace());

        UserAuthentication authentication = userAuthenticationRepository
                .findByProviderAndProviderUserId(
                        AuthenticationProvider.GOOGLE,
                        DEMO_PROVIDER_USER_ID)
                .orElseGet(UserAuthentication::new);

        if (authentication.getUser() != null
                && !authentication.getUser().getId().equals(user.getId())) {
            throw new IllegalStateException(
                    "The public demo authentication identity is already assigned to another account.");
        }

        authentication.setUser(user);
        authentication.setProvider(AuthenticationProvider.GOOGLE);
        authentication.setProviderUserId(DEMO_PROVIDER_USER_ID);
        userAuthenticationRepository.save(authentication);
    }
}
