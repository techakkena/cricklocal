package com.cricklocal.repository;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TeamPlayerRepository extends JpaRepository<TeamPlayer, Long> {

    Optional<TeamPlayer> findByTeamAndPlayer(
            Team team,
            Player player
    );

    boolean existsByTeamAndJerseyNumberAndActiveTrue(
            Team team,
            Integer jerseyNumber
    );

    List<TeamPlayer> findByTeamAndActiveTrue(Team team);

    List<TeamPlayer> findByPlayerAndActiveTrue(Player player);

    @Query("""
        select tp
        from TeamPlayer tp
        join fetch tp.player p
        join fetch tp.team t
        left join fetch t.captain captain
        where t.id = :teamId
        and tp.active = true
        and p.active = true
        order by tp.jerseyNumber asc, p.displayName asc
        """)
        List<TeamPlayer> findActivePublicRosterByTeamId(
                @Param("teamId") Long teamId
    );

    /**
     * A player must remain with the same team while a shared series is active.
     * Inactive membership rows are intentionally included so removing a player
     * from a team does not allow switching teams midway through that series.
     * Deactivated teams and completed/cancelled series release the player.
     */
    @Query("""
        select count(tp) > 0
        from TeamPlayer tp
        where tp.player = :player
          and tp.team <> :team
          and tp.team.active = true
          and exists (
              select stExisting.id
              from SeriesTeam stExisting, SeriesTeam stTarget
              where stExisting.team = tp.team
                and stTarget.team = :team
                and stExisting.series = stTarget.series
                )
        """)
    boolean existsAssignmentInAnotherTeamOfActiveSeries(
            @Param("player") Player player,
            @Param("team") Team team
    );

    /**
     * Finds fixtures for teams where this player currently has an active
     * roster membership. SCHEDULED and LIVE fixtures prevent roster transfer.
     */
    @Query("""
        select mt.match
        from TeamPlayer tp, MatchTeam mt
        where tp.player = :player
          and tp.active = true
          and mt.team = tp.team
          and mt.match.status in :statuses
        order by mt.match.scheduledAt asc, mt.match.id asc
        """)
    List<Match> findOpenMatchesForPlayer(
            @Param("player") Player player,
            @Param("statuses") Collection<MatchStatus> statuses
    );
}