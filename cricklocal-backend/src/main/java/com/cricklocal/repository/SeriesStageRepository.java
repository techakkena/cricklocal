package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesStage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesStageRepository
        extends JpaRepository<SeriesStage, Long> {

    List<SeriesStage> findBySeriesOrderByStageNumberAsc(
            Series series
    );

    Optional<SeriesStage> findBySeriesAndStageNumber(
            Series series,
            Integer stageNumber
    );

    Optional<SeriesStage> findByIdAndSeries(
            Long id,
            Series series
    );

    boolean existsBySeriesAndNameIgnoreCase(
            Series series,
            String name
    );
}