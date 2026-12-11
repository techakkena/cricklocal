package com.cricklocal.repository;

import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesFixtureDrawPoolOption;
import com.cricklocal.entity.SeriesFixtureSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesFixtureDrawPoolOptionRepository
        extends JpaRepository<SeriesFixtureDrawPoolOption, Long> {

    List<SeriesFixtureDrawPoolOption> findBySlotOrderByIdAsc(
            SeriesFixtureSlot slot
    );

    List<SeriesFixtureDrawPoolOption> findBySourceFixture(
            SeriesFixture sourceFixture
    );

    boolean existsBySourceFixture(
            SeriesFixture sourceFixture
    );

    Optional<SeriesFixtureDrawPoolOption> findByIdAndSlot(
            Long id,
            SeriesFixtureSlot slot
    );
}