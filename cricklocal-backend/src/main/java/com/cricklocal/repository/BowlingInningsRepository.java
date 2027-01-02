package com.cricklocal.repository;

import com.cricklocal.entity.BowlingInnings;
import com.cricklocal.entity.Innings;
import com.cricklocal.entity.Player;
import com.cricklocal.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BowlingInningsRepository
        extends JpaRepository<BowlingInnings, Long> {

    Optional<BowlingInnings> findByInningsAndPlayer(
            Innings innings,
            Player player
    );

    List<BowlingInnings> findByPlayer(Player player);

    boolean existsByInningsAndPlayer(
            Innings innings,
            Player player
    );

    List<BowlingInnings> findByInningsOrderByIdAsc(
            Innings innings
    );

        @Query("""
            select bi
            from BowlingInnings bi
            join fetch bi.player
            where bi.innings = :innings
            order by bi.id asc
            """)
    List<BowlingInnings> findScorecardBowlingByInnings(
            Innings innings
    );

    void deleteByInnings(Innings innings);

    @Query("""
                select bi
                from BowlingInnings bi
                join fetch bi.innings i
                join fetch bi.player p
                join i.match m
                where p = :player
                and m.status = :status
                order by i.id asc
                """)
        List<BowlingInnings> findCareerBowlingByPlayer(
                Player player,
                MatchStatus status
    );

    @Query("""
                select bi.player.id,
                       bi.player.displayName,
                       sum(bi.wickets),
                       sum(bi.runsConceded),
                       sum(bi.ballsBowled),
                       count(distinct bi.innings.match.id)
                from BowlingInnings bi
                where bi.innings.match.status = :status
                group by bi.player.id, bi.player.displayName
                order by sum(bi.wickets) desc
                """)
    List<Object[]> findTopWicketTakers(MatchStatus status);

    @Query("""
                select bi.player.id,
                        bi.player.displayName,
                        sum(bi.wickets),
                        sum(bi.runsConceded),
                        sum(bi.ballsBowled),
                        sum(bi.maidens)
                from BowlingInnings bi
                where bi.innings.match.series.id = :seriesId
                and bi.innings.match.status = :status
                group by bi.player.id, bi.player.displayName
                having sum(bi.wickets) > 0
                order by sum(bi.wickets) desc,
                        sum(bi.runsConceded) asc,
                        sum(bi.ballsBowled) asc,
                        bi.player.displayName asc
                """)
                List<Object[]> findTopSeriesBowlers(
                        @Param("seriesId") Long seriesId,
                        @Param("status") MatchStatus status,
                        Pageable pageable
   );

    @Query("""
            select bi
            from BowlingInnings bi
            join fetch bi.player p
            join fetch bi.innings i
            join fetch i.match m
            where m.status = :status
            """)
    List<BowlingInnings> findAllCompletedMatchBowling(
            @Param("status") MatchStatus status
    );

    @Query("""
            select bi
            from BowlingInnings bi
            join fetch bi.player p
            join fetch bi.innings i
            join fetch i.match m
            where m.status = :status
            and m.series.id = :seriesId
            """)
    List<BowlingInnings> findSeriesCompletedMatchBowling(
            @Param("status") MatchStatus status,
            @Param("seriesId") Long seriesId
    );

}
