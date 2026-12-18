package com.cricklocal.service;

import com.cricklocal.entity.AdminEntitlement;
import com.cricklocal.entity.AdminRoleHistory;
import com.cricklocal.entity.User;
import com.cricklocal.repository.AdminEntitlementRepository;
import com.cricklocal.repository.AdminRoleHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AdminRoleHistoryService {

    private final AdminRoleHistoryRepository historyRepository;
    private final AdminEntitlementRepository entitlementRepository;

    public AdminRoleHistoryService(
            AdminRoleHistoryRepository historyRepository,
            AdminEntitlementRepository entitlementRepository) {
        this.historyRepository = historyRepository;
        this.entitlementRepository = entitlementRepository;
    }

    @Transactional
    public void startAdminPeriod(User user, User assignedBy, Instant startedAt) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("A persisted user is required");
        }
        if (historyRepository.existsByUser_IdAndRevokedAtIsNull(user.getId())) {
            throw new IllegalStateException("An active Admin period already exists");
        }

        AdminRoleHistory history = new AdminRoleHistory();
        history.setUser(user);
        history.setAssignedBy(assignedBy);
        history.setStartedAt(startedAt == null ? Instant.now() : startedAt);
        historyRepository.save(history);
    }

    @Transactional
    public void closeAdminPeriod(User user, User revokedBy, Instant revokedAt) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("A persisted user is required");
        }

        Instant closedAt = revokedAt == null ? Instant.now() : revokedAt;
        AdminRoleHistory history = historyRepository
                .findFirstByUser_IdAndRevokedAtIsNullOrderByStartedAtDesc(user.getId())
                .orElseGet(() -> createConservativeLegacyPeriod(user, revokedBy, closedAt));

        history.setRevokedBy(revokedBy);
        history.setRevokedAt(closedAt);
        historyRepository.save(history);
    }

    private AdminRoleHistory createConservativeLegacyPeriod(
            User user,
            User revokedBy,
            Instant closedAt) {
        AdminRoleHistory history = new AdminRoleHistory();
        history.setUser(user);
        history.setAssignedBy(null);

        AdminEntitlement entitlement = entitlementRepository.findByUser(user).orElse(null);
        Instant knownStart = entitlement == null ? null : entitlement.getStartsAt();

        // Never infer an earlier Admin start from account creation. If no
        // entitlement timestamp exists, only the period ending now is recorded.
        history.setStartedAt(knownStart != null && !knownStart.isAfter(closedAt)
                ? knownStart : closedAt);
        history.setRevokedBy(revokedBy);
        return history;
    }
}
