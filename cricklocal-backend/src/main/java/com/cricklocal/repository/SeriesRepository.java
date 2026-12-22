package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Series s where s.id = :seriesId")
    Optional<Series> findByIdForUpdate(
            @Param("seriesId") Long seriesId
    );

    java.util.List<Series> findByCreatedBy_Id(Long userId);

    java.util.List<Series> findByWorkspace_Id(Long workspaceId);

    java.util.List<Series> findByWorkspace_IdOrWorkspaceIsNull(Long workspaceId);

    boolean existsByIdAndWorkspace_Id(Long id, Long workspaceId);

    boolean existsByIdAndWorkspaceIsNull(Long id);
}