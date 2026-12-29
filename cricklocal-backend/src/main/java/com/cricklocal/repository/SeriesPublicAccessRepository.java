package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesPublicAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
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
        select access
        from SeriesPublicAccess access
        join fetch access.series series
        where access.active = true
          and (
              lower(series.name) like concat('%', :query, '%')
              or exists (
                  select matchEntity.id
                  from Match matchEntity
                  where matchEntity.series = series
                    and lower(matchEntity.name) like concat('%', :query, '%')
              )
          )
        order by series.startDate desc, series.id desc
        """)
    List<SeriesPublicAccess> searchActivePublishedSeries(
            @Param("query") String query,
            Pageable pageable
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