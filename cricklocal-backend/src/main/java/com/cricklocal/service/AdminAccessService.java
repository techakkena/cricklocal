package com.cricklocal.service;

import com.cricklocal.entity.AdminEntitlement;
import com.cricklocal.enums.AdminSubscriptionStatus;
import com.cricklocal.entity.User;
import com.cricklocal.repository.AdminEntitlementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Resolves the time-limited operational Admin trial.
 *
 * New Admin grants are explicitly stored with a 90-day expiry. For existing
 * legacy entitlements that have a null expiresAt, the original startsAt (or
 * createdAt when startsAt is absent) is used to calculate the same 90-day
 * expiry. This prevents old null-expiry records from becoming permanent.
 */
@Service
public class AdminAccessService {

    public static final long ADMIN_TRIAL_DAYS = 90L;
    public static final long STANDARD_TRIAL_DAYS = 30L;

    private final AdminEntitlementRepository adminEntitlementRepository;
    private final String superAdminEmail;

    public AdminAccessService(
            AdminEntitlementRepository adminEntitlementRepository,
            @Value("${app.security.super-admin-email:}") String superAdminEmail
    ) {
        this.adminEntitlementRepository = adminEntitlementRepository;
        this.superAdminEmail = superAdminEmail;
    }

    @Transactional(readOnly = true)
    public boolean hasActiveAdminAccess(User user) {

        if (user == null
                || user.getAccountStatus() != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            return false;
        }

        if (Boolean.TRUE.equals(user.getDemoAccount())
                && user.getRole() == com.cricklocal.entity.UserRole.ADMIN) {
            return true;
        }

        if (isConfiguredSuperAdmin(user)) {
            return true;
        }

        AdminEntitlement entitlement =
                adminEntitlementRepository
                        .findByUser(user)
                        .orElse(null);

        if (entitlement == null
                || entitlement.getStatus() != AdminSubscriptionStatus.ACTIVE) {
            return false;
        }

        Instant now = Instant.now();

        if (entitlement.getStartsAt() != null
                && entitlement.getStartsAt().isAfter(now)) {
            return false;
        }

        Instant effectiveExpiry = resolveExpiry(entitlement);
        return effectiveExpiry != null && effectiveExpiry.isAfter(now);
    }

    /**
     * A new PLAYER account receives Admin-level cricket management features
     * for the first 30 days after account creation. The account's actual role
     * remains PLAYER and this does not grant Super Admin/user-management rights.
     */
    @Transactional(readOnly = true)
    public boolean hasActiveStandardTrial(User user) {
        if (user == null
                || user.getRole() != com.cricklocal.entity.UserRole.PLAYER
                || user.getAccountStatus() != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            return false;
        }

        // A standard trial is a one-time new-account benefit. Once the
        // account has ever received an Admin entitlement, withdrawing or
        // expiring that separate grant must not reactivate the standard trial.
        if (adminEntitlementRepository.findByUser(user).isPresent()) {
            return false;
        }

        Instant expiresAt = getStandardTrialExpiresAt(user);
        return expiresAt != null && expiresAt.isAfter(Instant.now());
    }

    /**
     * Returns the standard trial expiry derived from users.created_at.
     */
    public Instant getStandardTrialExpiresAt(User user) {
        if (user == null || user.getCreatedAt() == null) {
            return null;
        }

        return user.getCreatedAt().plus(STANDARD_TRIAL_DAYS, ChronoUnit.DAYS);
    }

    /**
     * Shared check for controller endpoints that require operational Admin
     * features. Standard trials apply only to PLAYER accounts; an expired
     * ADMIN entitlement cannot fall back to the standard trial.
     */
    @Transactional(readOnly = true)
    public boolean hasActiveAdminFeatureAccess(User user) {
        if (user == null
                || user.getAccountStatus() != com.cricklocal.entity.UserAccountStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getActive())) {
            return false;
        }

        if (user.getRole() == com.cricklocal.entity.UserRole.SUPER_ADMIN) {
            return true;
        }

        if (user.getRole() == com.cricklocal.entity.UserRole.ADMIN) {
            return hasActiveAdminAccess(user);
        }

        return user.getRole() == com.cricklocal.entity.UserRole.PLAYER
                && hasActiveStandardTrial(user);
    }

    /**
     * Returns the effective Admin trial start time, including legacy records.
     */
    @Transactional(readOnly = true)
    public Instant getAdminAccessStartsAt(User user) {
        if (user == null) {
            return null;
        }

        return adminEntitlementRepository.findByUser(user)
                .map(this::resolveStart)
                .orElse(null);
    }

    /**
     * Returns the effective Admin trial expiry. Legacy records with a null
     * expiresAt are treated as 90-day grants from startsAt/createdAt.
     */
    @Transactional(readOnly = true)
    public Instant getAdminAccessExpiresAt(User user) {
        if (user == null) {
            return null;
        }

        return adminEntitlementRepository.findByUser(user)
                .map(this::resolveExpiry)
                .orElse(null);
    }

    private Instant resolveStart(AdminEntitlement entitlement) {
        if (entitlement.getStartsAt() != null) {
            return entitlement.getStartsAt();
        }
        return entitlement.getCreatedAt();
    }

    private Instant resolveExpiry(AdminEntitlement entitlement) {
        if (entitlement.getExpiresAt() != null) {
            return entitlement.getExpiresAt();
        }

        Instant start = resolveStart(entitlement);
        return start == null
                ? null
                : start.plus(ADMIN_TRIAL_DAYS, ChronoUnit.DAYS);
    }

    private boolean isConfiguredSuperAdmin(User user) {

        String normalizedUserEmail =
                user.getEmail() == null
                        ? ""
                        : user.getEmail().trim().toLowerCase();

        String normalizedSuperAdminEmail =
                superAdminEmail == null
                        ? ""
                        : superAdminEmail.trim().toLowerCase();

        return !normalizedSuperAdminEmail.isBlank()
                && normalizedUserEmail.equals(normalizedSuperAdminEmail);
    }

    @Transactional
    public AdminEntitlement activateAdminAccess(
            User user,
            Instant startsAt,
            Instant expiresAt
    ) {
        AdminEntitlement entitlement =
                adminEntitlementRepository
                        .findByUser(user)
                        .orElseGet(() -> {
                            AdminEntitlement newEntitlement =
                                    new AdminEntitlement();
                            newEntitlement.setUser(user);
                            return newEntitlement;
                        });

        entitlement.setStatus(AdminSubscriptionStatus.ACTIVE);
        entitlement.setStartsAt(startsAt);
        entitlement.setExpiresAt(expiresAt);

        return adminEntitlementRepository.save(entitlement);
    }

    @Transactional
    public void deactivateAdminAccess(User user) {
        adminEntitlementRepository
                .findByUser(user)
                .ifPresent(entitlement -> {
                    entitlement.setStatus(AdminSubscriptionStatus.CANCELLED);
                    adminEntitlementRepository.save(entitlement);
                });
    }
}
