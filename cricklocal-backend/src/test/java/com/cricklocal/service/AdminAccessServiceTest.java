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

    private User activeUser() {
        User user = new User();
        user.setEmail("admin@example.com");
        user.setAccountStatus(UserAccountStatus.ACTIVE);
        user.setActive(true);
        return user;
    }
}
