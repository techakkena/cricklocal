package com.cricklocal.repository;

import com.cricklocal.entity.AdminRoleHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AdminRoleHistoryRepository
        extends JpaRepository<AdminRoleHistory, Long> {

    Optional<AdminRoleHistory> findFirstByUser_IdAndRevokedAtIsNullOrderByStartedAtDesc(
            Long userId);

    boolean existsByUser_IdAndRevokedAtIsNull(Long userId);

    @Query("""
            select case when count(h) > 0 then true else false end
            from AdminRoleHistory h
            where h.user.id = :userId
              and h.startedAt <= :createdAt
              and (h.revokedAt is null or h.revokedAt >= :createdAt)
            """)
    boolean wasAdminAt(
            @Param("userId") Long userId,
            @Param("createdAt") java.time.Instant createdAt);
}
