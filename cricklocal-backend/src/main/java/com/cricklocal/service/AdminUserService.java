package com.cricklocal.service;

import com.cricklocal.dto.AdminUserCandidateResponse;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;
import java.time.Instant;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final AdminAccessService adminAccessService;

    public AdminUserService(
            UserRepository userRepository,
            AdminAccessService adminAccessService
    ) {
        this.userRepository = userRepository;
        this.adminAccessService = adminAccessService;
    }

    public List<User> getUsers() {
        return userRepository.findAll();
    }

    public List<AdminUserCandidateResponse> getEligiblePlayersForAdminPromotion() {
        return userRepository
                .findAllByRoleAndActiveTrueAndAccountStatus(
                        UserRole.PLAYER,
                        UserAccountStatus.ACTIVE
                )
                .stream()
                .map(user -> new AdminUserCandidateResponse(
                        user.getId(),
                        user.getDisplayName(),
                        user.getEmail(),
                        user.getRole().name()
                ))
                .toList();
    }

    @Transactional
    public User blockUser(Long userId) {

        User user = getUser(userId);

        user.setAccountStatus(UserAccountStatus.BLOCKED);
        user.setActive(false);

        return userRepository.save(user);
    }

    @Transactional
    public User activateUser(Long userId) {

        User user = getUser(userId);

        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);

        return userRepository.save(user);
    }

    @Transactional
    public User approveAdmin(Long userId) {

        User user = getUser(userId);

        if (user.getRole() != UserRole.PLAYER) {
            throw new IllegalStateException(
                    "Only PLAYER accounts can be promoted to ADMIN"
            );
        }

        if (user.getAccountStatus() != UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            throw new IllegalStateException(
                    "Inactive or blocked users cannot be promoted to ADMIN"
            );
        }

        // Grant an active admin entitlement as part of the promotion.
        // A null expiry means the entitlement does not expire automatically.
        adminAccessService.activateAdminAccess(
                user,
                Instant.now(),
                null
        );

        user.setRole(UserRole.ADMIN);

        return userRepository.save(user);
    }

    private User getUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found: " + userId
                        )
                );
    }
}