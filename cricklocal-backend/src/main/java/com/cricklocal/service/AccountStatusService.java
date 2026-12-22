package com.cricklocal.service;

import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserAuthentication;
import com.cricklocal.enums.AuthenticationProvider;
import com.cricklocal.repository.UserAuthenticationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AccountStatusService {

    private final UserAuthenticationRepository userAuthenticationRepository;

    public AccountStatusService(
            UserAuthenticationRepository userAuthenticationRepository) {
        this.userAuthenticationRepository =
                userAuthenticationRepository;
    }

    /**
     * Reads the local user ID and access state together before request
     * processing starts. The caller stores only the ID for JPA auditing.
     */
    @Transactional(readOnly = true)
    public Optional<AccountStatusSnapshot> getStatus(String providerUserId) {

        UserAuthentication authentication =
                userAuthenticationRepository
                        .findByProviderAndProviderUserId(
                                AuthenticationProvider.GOOGLE,
                                providerUserId)
                        .orElse(null);

        if (authentication == null) {
            return Optional.empty();
        }

        User user = authentication.getUser();
        boolean blocked =
                user.getAccountStatus() == UserAccountStatus.BLOCKED
                        || !Boolean.TRUE.equals(user.getActive());

        return Optional.of(new AccountStatusSnapshot(user.getId(), blocked));
    }

    public record AccountStatusSnapshot(Long userId, boolean blocked) {
    }
}
