package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesStage;
import com.cricklocal.entity.Match;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesFixtureRepository
        extends JpaRepository<SeriesFixture, Long> {

    List<SeriesFixture> findBySeriesOrderByFixtureNumberAsc(
            Series series
    );

    List<SeriesFixture> findByStageOrderByFixtureNumberAsc(
            SeriesStage stage
    );

    Optional<SeriesFixture> findByIdAndSeries(
            Long id,
            Series series
    );

    Optional<SeriesFixture> findBySeriesAndFixtureNumber(
            Series series,
            Integer fixtureNumber
    );

    boolean existsBySeriesAndFixtureNumber(
            Series series,
            Integer fixtureNumber
    );

    boolean existsByStage(SeriesStage stage);

    Optional<SeriesFixture> findByMatch(Match match);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from SeriesFixture f where f.id = :fixtureId")
    Optional<SeriesFixture> findByIdForUpdate(Long fixtureId);

}