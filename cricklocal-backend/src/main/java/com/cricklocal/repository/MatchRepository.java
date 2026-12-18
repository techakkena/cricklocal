package com.cricklocal.repository;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesStage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    boolean existsBySeriesAndMatchNumber(
            Series series,
            Integer matchNumber
    );

    @Query("""
        select distinct mt.match
        from MatchTeam mt, TeamPlayer tp
        where tp.player = :player
          and tp.active = true
          and tp.team.active = true
          and mt.team = tp.team
        order by mt.match.scheduledAt desc, mt.match.id desc
        """)
    List<Match> findMatchesForActivePlayerTeams(
            @Param("player") com.cricklocal.entity.Player player
    );

    List<Match> findBySeriesOrderByMatchNumberAsc(Series series);

    List<Match> findByCreatedBy_Id(Long userId);

    @Query("""
        select m
        from Match m
        order by m.scheduledAt desc, m.id desc
        """)
    List<Match> findMatchHistory();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.id = :matchId")
    Optional<Match> findByIdForUpdate(Long matchId);
    Optional<Match> findBySeriesAndMatchNumber(
            Series series,
            Integer matchNumber
    );

    boolean existsByStage(SeriesStage stage);

    boolean existsBySeriesAndMatchNumberAndIdNot(
            Series series,
            Integer matchNumber,
            Long id
    );
}