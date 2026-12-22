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
