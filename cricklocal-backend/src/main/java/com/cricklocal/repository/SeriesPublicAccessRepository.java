package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesPublicAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SeriesPublicAccessRepository
        extends JpaRepository<SeriesPublicAccess, Long> {

    Optional<SeriesPublicAccess> findFirstBySeriesAndActiveTrue(
            Series series
    );

    Optional<SeriesPublicAccess> findByAccessTokenAndActiveTrue(
            String accessToken
    );

    @Query("""
        select count(access.id)
        from SeriesPublicAccess access
        where access.accessToken = :displayToken
          and access.active = true
          and access.series.id = (
              select matchEntity.series.id
              from Match matchEntity
              where matchEntity.id = :matchId
          )
        """)
    long countActiveAccessForMatch(
            @Param("matchId") Long matchId,
            @Param("displayToken") String displayToken
    );
}