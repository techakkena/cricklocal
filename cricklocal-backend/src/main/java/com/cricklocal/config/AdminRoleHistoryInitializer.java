package com.cricklocal.config;

import com.cricklocal.entity.AdminEntitlement;
import com.cricklocal.entity.User;
import com.cricklocal.entity.UserAccountStatus;
import com.cricklocal.entity.UserRole;
import com.cricklocal.repository.AdminEntitlementRepository;
import com.cricklocal.repository.AdminRoleHistoryRepository;
import com.cricklocal.repository.UserRepository;
import com.cricklocal.service.AdminRoleHistoryService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Starts a tracked Admin tenure for Admin accounts that existed before role
 * history was introduced. Existing entitlement timestamps are preferred; when
 * they are unavailable, tracking starts at application startup rather than
 * guessing an earlier promotion date.
 */
@Component
public class AdminRoleHistoryInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final AdminEntitlementRepository entitlementRepository;
    private final AdminRoleHistoryRepository historyRepository;
    private final AdminRoleHistoryService historyService;

    public AdminRoleHistoryInitializer(
            UserRepository userRepository,
            AdminEntitlementRepository entitlementRepository,
            AdminRoleHistoryRepository historyRepository,
            AdminRoleHistoryService historyService) {
        this.userRepository = userRepository;
        this.entitlementRepository = entitlementRepository;
        this.historyRepository = historyRepository;
        this.historyService = historyService;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now();
        for (User admin : userRepository.findAllByRoleAndActiveTrueAndAccountStatus(
                UserRole.ADMIN,
                UserAccountStatus.ACTIVE)) {
            if (historyRepository.existsByUser_IdAndRevokedAtIsNull(admin.getId())) {
                continue;
            }

            AdminEntitlement entitlement =
                    entitlementRepository.findByUser(admin).orElse(null);
            Instant knownStart = entitlement == null ? null : entitlement.getStartsAt();
            Instant trackedStart = knownStart == null || knownStart.isAfter(now)
                    ? now
                    : knownStart;

            historyService.startAdminPeriod(admin, null, trackedStart);
        }
    }
}
