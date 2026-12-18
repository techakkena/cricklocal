package com.cricklocal.repository;

import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.SeriesStage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SeriesTeamRepository extends JpaRepository<SeriesTeam, Long> {

    Optional<SeriesTeam> findBySeriesAndTeam(
            Series series,
            Team team
    );

    Optional<SeriesTeam> findBySeriesAndDrawNumber(
            Series series,
            Integer drawNumber
   );

    boolean existsBySeriesAndTeam(
            Series series,
            Team team
    );

    List<SeriesTeam> findBySeries(Series series);

    List<SeriesTeam> findByTeam_IdIn(java.util.Collection<Long> teamIds);

    boolean existsByEntryStage(SeriesStage entryStage);

    boolean existsBySeries_IdAndTeam_Id(
                Long seriesId,
                Long teamId
    );
}