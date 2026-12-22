package com.cricklocal.service;

import com.cricklocal.entity.AdminEntitlement;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.enums.AdminSubscriptionStatus;
import com.cricklocal.repository.AdminEntitlementRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAccessServiceTest {

    @Test
    void legacyEntitlementWithNullExpiryUsesNinetyDaysFromStart() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User user = activeUser();
        Instant startsAt = Instant.now().minus(30, ChronoUnit.DAYS);

        AdminEntitlement entitlement = new AdminEntitlement();
        entitlement.setUser(user);
        entitlement.setStatus(AdminSubscriptionStatus.ACTIVE);
        entitlement.setStartsAt(startsAt);

        when(repository.findByUser(user)).thenReturn(Optional.of(entitlement));

        AdminAccessService service = new AdminAccessService(repository, "");

        assertTrue(service.hasActiveAdminAccess(user));
        assertEquals(
                startsAt.plus(AdminAccessService.ADMIN_TRIAL_DAYS, ChronoUnit.DAYS),
                service.getAdminAccessExpiresAt(user)
        );
    }

    @Test
    void legacyEntitlementExpiresAfterNinetyDays() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User user = activeUser();
        Instant startsAt = Instant.now().minus(91, ChronoUnit.DAYS);

        AdminEntitlement entitlement = new AdminEntitlement();
        entitlement.setUser(user);
        entitlement.setStatus(AdminSubscriptionStatus.ACTIVE);
        entitlement.setStartsAt(startsAt);

        when(repository.findByUser(user)).thenReturn(Optional.of(entitlement));

        AdminAccessService service = new AdminAccessService(repository, "");

        assertFalse(service.hasActiveAdminAccess(user));
    }

    @Test
    void activePlayerStandardTrialProvidesAdminFeatureAccessForThirtyDays() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User player = mock(User.class);
        Instant createdAt = Instant.now().minus(5, ChronoUnit.DAYS);

        when(player.getRole()).thenReturn(com.cricklocal.entity.UserRole.PLAYER);
        when(player.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(player.getActive()).thenReturn(true);
        when(player.getCreatedAt()).thenReturn(createdAt);

        AdminAccessService service = new AdminAccessService(repository, "");

        assertTrue(service.hasActiveStandardTrial(player));
        assertTrue(service.hasActiveAdminFeatureAccess(player));
        assertEquals(
                createdAt.plus(AdminAccessService.STANDARD_TRIAL_DAYS, ChronoUnit.DAYS),
                service.getStandardTrialExpiresAt(player)
        );
    }

    @Test
    void expiredPlayerStandardTrialNoLongerProvidesAdminFeatureAccess() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User player = mock(User.class);

        when(player.getRole()).thenReturn(com.cricklocal.entity.UserRole.PLAYER);
        when(player.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(player.getActive()).thenReturn(true);
        when(player.getCreatedAt()).thenReturn(
                Instant.now().minus(31, ChronoUnit.DAYS)
        );

        AdminAccessService service = new AdminAccessService(repository, "");

        assertFalse(service.hasActiveStandardTrial(player));
        assertFalse(service.hasActiveAdminFeatureAccess(player));
    }

    @Test
    void viewerAndExpiredAdminDoNotReceiveStandardTrialAdminFeatures() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User viewer = mock(User.class);
        when(viewer.getRole()).thenReturn(com.cricklocal.entity.UserRole.VIEWER);
        when(viewer.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(viewer.getActive()).thenReturn(true);
        when(viewer.getCreatedAt()).thenReturn(Instant.now());

        User admin = mock(User.class);
        when(admin.getRole()).thenReturn(com.cricklocal.entity.UserRole.ADMIN);
        when(admin.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(admin.getActive()).thenReturn(true);
        when(admin.getCreatedAt()).thenReturn(Instant.now());
        when(repository.findByUser(admin)).thenReturn(Optional.empty());

        AdminAccessService service = new AdminAccessService(repository, "");

        assertFalse(service.hasActiveAdminFeatureAccess(viewer));
        assertFalse(service.hasActiveAdminFeatureAccess(admin));
    }

    @Test
    void previouslyPromotedPlayerCannotReactivateStandardTrialAfterAdminWithdrawal() {
        AdminEntitlementRepository repository = mock(AdminEntitlementRepository.class);
        User player = mock(User.class);
        AdminEntitlement withdrawnEntitlement = new AdminEntitlement();
        withdrawnEntitlement.setUser(player);
        withdrawnEntitlement.setStatus(AdminSubscriptionStatus.CANCELLED);

        when(player.getRole()).thenReturn(com.cricklocal.entity.UserRole.PLAYER);
        when(player.getAccountStatus()).thenReturn(UserAccountStatus.ACTIVE);
        when(player.getActive()).thenReturn(true);
        when(player.getCreatedAt()).thenReturn(Instant.now().minus(5, ChronoUnit.DAYS));
        when(repository.findByUser(player)).thenReturn(Optional.of(withdrawnEntitlement));

        AdminAccessService service = new AdminAccessService(repository, "");

        assertFalse(service.hasActiveStandardTrial(player));
        assertFalse(service.hasActiveAdminFeatureAccess(player));
    }

    private User activeUser() {
        User user = new User();
        user.setEmail("admin@example.com");
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);
        return user;
    }
}
