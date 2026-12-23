package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserRole;
import com.cricklocal.entity.UserAuthentication;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.enums.AuthenticationProvider;
import com.cricklocal.repository.UserAuthenticationRepository;
import com.cricklocal.repository.UserRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.hibernate.Hibernate;

import java.time.Instant;

@Service
public class AuthenticationService {

    private final UserRepository userRepository;
    private final UserAuthenticationRepository userAuthenticationRepository;
    private final WorkspaceService workspaceService;

    @Autowired
    public AuthenticationService(
            UserRepository userRepository,
            UserAuthenticationRepository userAuthenticationRepository,
            WorkspaceService workspaceService
    ) {
        this.userRepository = userRepository;
        this.userAuthenticationRepository = userAuthenticationRepository;
        this.workspaceService = workspaceService;
    }

    // Kept for existing focused unit tests that do not exercise workspace creation.
    public AuthenticationService(
            UserRepository userRepository,
            UserAuthenticationRepository userAuthenticationRepository
    ) {
        this.userRepository = userRepository;
        this.userAuthenticationRepository = userAuthenticationRepository;
        this.workspaceService = null;
    }

    @Transactional
    public User processGoogleLogin(OAuth2User oauth2User) {

        String providerUserId = oauth2User.getAttribute("sub");
        String email = oauth2User.getAttribute("email");
        String displayName = oauth2User.getAttribute("name");

        Boolean emailVerified =
                oauth2User.getAttribute("email_verified");

        if (providerUserId == null || providerUserId.isBlank()) {
            throw new IllegalStateException("Google user ID is missing");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Google email is missing");
        }

        if (!Boolean.TRUE.equals(emailVerified)) {
            throw new IllegalStateException(
                    "Google email address is not verified"
            );
        }

        String normalizedEmail = email.trim().toLowerCase();

        UserAuthentication authentication =
                userAuthenticationRepository
                        .findByProviderAndProviderUserId(
                                AuthenticationProvider.GOOGLE,
                                providerUserId
                        )
                        .orElse(null);

        if (authentication != null) {

            User user = authentication.getUser();
            if (workspaceService != null && user.getWorkspace() == null) {
                workspaceService.ensureDefaultWorkspaceForUser(user);
            }
            Hibernate.initialize(user);
            Hibernate.initialize(user.getWorkspace());

            authentication.setLastLoginAt(Instant.now());
            userAuthenticationRepository.save(authentication);

            return user;
        }

        User user = userRepository
                .findByEmail(normalizedEmail)
                .orElse(null);

        if (user == null) {

            // During the initial rollout, only verified Gmail addresses may
            // create new CricketLocal accounts. Existing linked accounts are
            // not affected by this registration-only restriction.
            if (!normalizedEmail.endsWith("@gmail.com")) {
                throw new IllegalArgumentException(
                        "New CricketLocal accounts can currently be created only with a @gmail.com address."
                );
            }

            user = new User();

            user.setEmail(normalizedEmail);

            user.setDisplayName(
                    displayName != null && !displayName.isBlank()
                            ? displayName
                            : normalizedEmail
            );

            user.setRole(UserRole.PLAYER);
            user.setAccountStatus(UserAccountStatus.ACTIVE);
            user.setActive(true);

            user = userRepository.save(user);
            if (workspaceService != null) {
                workspaceService.ensureDefaultWorkspaceForUser(user);
            }
        }

        // A user found by email without an assigned workspace is still an
        // independent account unless a completed player invitation explicitly
        // links it to a club workspace.
        if (workspaceService != null && user.getWorkspace() == null) {
            workspaceService.ensureDefaultWorkspaceForUser(user);
        }

        UserAuthentication newAuthentication =
                new UserAuthentication();

        newAuthentication.setUser(user);
        newAuthentication.setProvider(
                AuthenticationProvider.GOOGLE
        );
        newAuthentication.setProviderUserId(providerUserId);
        newAuthentication.setLastLoginAt(Instant.now());

        userAuthenticationRepository.save(newAuthentication);

        return user;
    }

    @Transactional
    public User getUserForGoogleLogin(OAuth2User oauth2User) {

        String providerUserId =
                oauth2User.getAttribute("sub");

        if (providerUserId == null || providerUserId.isBlank()) {
            throw new IllegalStateException(
                    "Google user ID is missing"
            );
        }

        UserAuthentication authentication =
                userAuthenticationRepository
                        .findByProviderAndProviderUserId(
                                AuthenticationProvider.GOOGLE,
                                providerUserId
                        )
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "CricketLocal Google identity not found"
                                )
                        );

        User user = authentication.getUser();
        Hibernate.initialize(user);
        Hibernate.initialize(user.getWorkspace());

        // Any account still missing a workspace after startup migration is
        // treated as independent by default. A completed invitation explicitly
        // changes it to the workspace persisted on the invited Player record.
        if (workspaceService != null && user.getWorkspace() == null) {
            workspaceService.ensureDefaultWorkspaceForUser(user);
            Hibernate.initialize(user.getWorkspace());
        }

        return user;
    }
}