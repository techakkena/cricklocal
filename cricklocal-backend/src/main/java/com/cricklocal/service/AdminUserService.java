package com.cricklocal.service;

import com.cricklocal.dto.AdminUserCandidateResponse;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.UserRepository;
import com.cricklocal.repository.UserPermissionOverrideRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.time.Instant;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final AdminAccessService adminAccessService;
    private final AdminRoleHistoryService adminRoleHistoryService;
    private final UserPermissionOverrideRepository userPermissionOverrideRepository;

    public AdminUserService(
            UserRepository userRepository,
            AdminAccessService adminAccessService,
            AdminRoleHistoryService adminRoleHistoryService,
            UserPermissionOverrideRepository userPermissionOverrideRepository
    ) {
        this.userRepository = userRepository;
        this.adminAccessService = adminAccessService;
        this.adminRoleHistoryService = adminRoleHistoryService;
        this.userPermissionOverrideRepository = userPermissionOverrideRepository;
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

    public List<AdminUserCandidateResponse> getAdministrators() {
        return userRepository.findAll()
                .stream()
                .filter(user -> user.getRole() == UserRole.ADMIN)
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
    public User approveAdmin(Long userId, User changedBy) {
        requirePromotionActor(changedBy);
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
        User savedUser = userRepository.save(user);
        userPermissionOverrideRepository.deleteByUser_Id(user.getId());
        adminRoleHistoryService.startAdminPeriod(savedUser, changedBy, Instant.now());
        return savedUser;
    }

    @Transactional
    public User withdrawAdmin(Long userId, UserRole targetRole, User changedBy) {
        requireSuperAdminActor(changedBy);
        if (targetRole != UserRole.PLAYER && targetRole != UserRole.VIEWER) {
            throw new IllegalArgumentException(
                    "Admin privileges can only be withdrawn to PLAYER or VIEWER");
        }

        User user = getUser(userId);
        if (user.getRole() != UserRole.ADMIN) {
            throw new IllegalStateException("Only ADMIN accounts can be withdrawn");
        }

        adminRoleHistoryService.closeAdminPeriod(user, changedBy, Instant.now());
        adminAccessService.deactivateAdminAccess(user);
        userPermissionOverrideRepository.deleteByUser_Id(user.getId());
        user.setRole(targetRole);
        return userRepository.save(user);
    }

    private void requirePromotionActor(User actor) {
        boolean activeActor = actor != null
                && actor.getAccountStatus() == UserAccountStatus.ACTIVE
                && Boolean.TRUE.equals(actor.getActive());

        boolean activeSuperAdmin = activeActor
                && actor.getRole() == UserRole.SUPER_ADMIN;

        boolean activeAdmin = activeActor
                && actor.getRole() == UserRole.ADMIN
                && adminAccessService.hasActiveAdminAccess(actor);

        if (!activeSuperAdmin && !activeAdmin) {
            throw new AccessDeniedException(
                    "Only an active Admin or Super Admin can promote players to Admin");
        }
    }

    private void requireSuperAdminActor(User actor) {
        if (actor == null || actor.getRole() != UserRole.SUPER_ADMIN
                || actor.getAccountStatus() != UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(actor.getActive())) {
            throw new AccessDeniedException("Only an active Super Admin can change user roles");
        }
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