package com.cricklocal.repository;

import com.cricklocal.entity.BattingInnings;
import com.cricklocal.entity.Innings;
import com.cricklocal.entity.Player;
import com.cricklocal.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BattingInningsRepository
        extends JpaRepository<BattingInnings, Long> {

    Optional<BattingInnings> findByInningsAndPlayer(
            Innings innings,
            Player player
    );

    List<BattingInnings> findByPlayer(Player player);

    boolean existsByInningsAndPlayer(
            Innings innings,
            Player player
    );

    List<BattingInnings> findByInningsOrderByBattingPositionAsc(
            Innings innings
    );

        @Query("""
            select bi
            from BattingInnings bi
            join fetch bi.player
            where bi.innings = :innings
            order by bi.battingPosition asc
            """)
    List<BattingInnings> findScorecardBattingByInnings(
            Innings innings
    );

    void deleteByInnings(Innings innings);

    @Query("""
                select bi
                from BattingInnings bi
                join fetch bi.innings i
                join fetch bi.player p
                join i.match m
                where p = :player
                and m.status = :status
                order by i.id asc
                """)
        List<BattingInnings> findCareerBattingByPlayer(
                Player player,
                MatchStatus status
    );

     @Query("""
                select bi.player.id,
                       bi.player.displayName,
                       sum(bi.runs),
                       sum(bi.ballsFaced),
                       count(distinct bi.innings.match.id)
                from BattingInnings bi
                where bi.innings.match.status = :status
                group by bi.player.id, bi.player.displayName
                order by sum(bi.runs) desc
                """)
    List<Object[]> findTopRunScorers(MatchStatus status);

    @Query("""
                select bi.player.id,
                        bi.player.displayName,
                        sum(bi.runs),
                        sum(bi.ballsFaced),
                        sum(bi.fours),
                        sum(bi.sixes)
                from BattingInnings bi
                where bi.innings.match.series.id = :seriesId
                and bi.innings.match.status = :status
                group by bi.player.id, bi.player.displayName
                having sum(bi.runs) > 0
                order by sum(bi.runs) desc,
                        sum(bi.ballsFaced) asc,
                        bi.player.displayName asc
                """)
                List<Object[]> findTopSeriesBatsmen(
                        @Param("seriesId") Long seriesId,
                        @Param("status") MatchStatus status,
                        Pageable pageable
    );

    @Query("""
            select bi
            from BattingInnings bi
            join fetch bi.player p
            join fetch bi.innings i
            join fetch i.match m
            where m.status = :status
            """)
    List<BattingInnings> findAllCompletedMatchBatting(
            @Param("status") MatchStatus status
    );

    @Query("""
            select bi
            from BattingInnings bi
            join fetch bi.player p
            join fetch bi.innings i
            join fetch i.match m
            where m.status = :status
            and m.series.id = :seriesId
            """)
    List<BattingInnings> findSeriesCompletedMatchBatting(
            @Param("status") MatchStatus status,
            @Param("seriesId") Long seriesId
    );

}
