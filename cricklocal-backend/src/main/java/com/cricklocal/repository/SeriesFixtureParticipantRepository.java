package com.cricklocal.repository;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.SeriesFixtureParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeriesFixtureParticipantRepository
        extends JpaRepository<SeriesFixtureParticipant, Long> {

    List<SeriesFixtureParticipant> findByMatchOrderBySideAsc(
            Match match
    );

    List<SeriesFixtureParticipant> findBySourceMatch(
            Match sourceMatch
    );
}