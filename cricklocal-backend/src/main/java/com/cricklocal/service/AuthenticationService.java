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
                user.setWorkspace(
                        workspaceService.ensureLegacyWorkspaceForUser(user.getId()));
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
                workspaceService.createPersonalWorkspace(user);
            }
        }

        // A user found by email already existed before this Google identity
        // was linked; keep such legacy accounts in the shared CMR workspace.
        // Only the newly-created-user branch above receives a personal workspace.
        if (workspaceService != null && user.getWorkspace() == null) {
            user.setWorkspace(
                    workspaceService.ensureLegacyWorkspaceForUser(user.getId()));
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

        // Accounts created before workspace isolation are mapped to the legacy
        // CMR workspace on first authenticated use. New Google registrations
        // already have their independent workspace assigned in processGoogleLogin.
        if (workspaceService != null && user.getWorkspace() == null) {
            user.setWorkspace(
                    workspaceService.ensureLegacyWorkspaceForUser(user.getId()));
            Hibernate.initialize(user.getWorkspace());
        }

        return user;
    }
}