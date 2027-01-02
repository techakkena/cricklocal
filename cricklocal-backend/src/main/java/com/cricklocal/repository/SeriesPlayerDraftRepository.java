package com.cricklocal.repository;

import com.cricklocal.entity.SeriesPlayerDraft;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SeriesPlayerDraftRepository extends JpaRepository<SeriesPlayerDraft, Long> {

    Optional<SeriesPlayerDraft> findBySeries_Id(Long seriesId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from SeriesPlayerDraft d where d.series.id = :seriesId")
    Optional<SeriesPlayerDraft> findBySeriesIdForUpdate(@Param("seriesId") Long seriesId);
}
