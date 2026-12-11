package com.cricklocal.repository;

import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesFixtureSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesFixtureSlotRepository
        extends JpaRepository<SeriesFixtureSlot, Long> {

    List<SeriesFixtureSlot> findByFixtureOrderBySideAsc(
            SeriesFixture fixture
    );

    List<SeriesFixtureSlot> findBySourceFixture(
            SeriesFixture sourceFixture
    );

    boolean existsBySourceFixture(
            SeriesFixture sourceFixture
    );

    Optional<SeriesFixtureSlot> findByIdAndFixture(
            Long id,
            SeriesFixture fixture
    );
}