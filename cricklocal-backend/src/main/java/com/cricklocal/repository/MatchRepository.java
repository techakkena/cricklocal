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

    /*
     * Keep the selected Match entity explicitly aliased. With SELECT DISTINCT,
     * PostgreSQL requires ORDER BY expressions to refer to selected columns.
     * Navigating mt.match.id directly can be rendered as match_teams.match_id,
     * which is not part of the selected Match row.
     */
    @Query("""
        select distinct m
        from MatchTeam mt
        join mt.match m,
             TeamPlayer tp
        where tp.player = :player
          and tp.active = true
          and tp.team.active = true
          and mt.team = tp.team
        order by m.scheduledAt desc, m.id desc
        """)
    List<Match> findMatchesForActivePlayerTeams(
            @Param("player") com.cricklocal.entity.Player player
    );

    List<Match> findBySeriesOrderByMatchNumberAsc(Series series);

    List<Match> findByCreatedBy_Id(Long userId);

    @Query("""
        select distinct m
        from Match m
        left join MatchTeam mt on mt.match = m
        where m.createdBy.workspace.id = :workspaceId
           or m.series.createdBy.workspace.id = :workspaceId
           or mt.team.createdBy.workspace.id = :workspaceId
        """)
    List<Match> findAllInWorkspace(@Param("workspaceId") Long workspaceId);

    @Query("""
        select count(m)
        from Match m
        left join MatchTeam mt on mt.match = m
        where m.id = :matchId
          and (m.createdBy.workspace.id = :workspaceId
               or m.series.createdBy.workspace.id = :workspaceId
               or mt.team.createdBy.workspace.id = :workspaceId)
        """)
    long countInWorkspace(
            @Param("matchId") Long matchId,
            @Param("workspaceId") Long workspaceId);

    default boolean existsInWorkspace(Long matchId, Long workspaceId) {
        return countInWorkspace(matchId, workspaceId) > 0;
    }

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