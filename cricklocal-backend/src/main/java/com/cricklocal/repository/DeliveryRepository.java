package com.cricklocal.repository;

import com.cricklocal.entity.Delivery;
import com.cricklocal.entity.Innings;
import com.cricklocal.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.cricklocal.enums.MatchStatus;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository
        extends JpaRepository<Delivery, Long> {

    Optional<Delivery> findByInningsAndDeliveryNumber(
            Innings innings,
            Integer deliveryNumber
    );

    List<Delivery> findByInningsOrderByDeliveryNumberAsc(
            Innings innings
    );

    long countByInnings(Innings innings);

    Optional<Delivery> findTopByInningsOrderByDeliveryNumberDesc(
            Innings innings
    );

    List<Delivery> findByInningsAndBatter(
            Innings innings,
            Player batter
    );

    List<Delivery> findByInningsAndBowler(
            Innings innings,
            Player bowler
    );

    boolean existsByInningsAndDeliveryNumber(
            Innings innings,
            Integer deliveryNumber
    );

    @Query("""
            select d
            from Delivery d
            join fetch d.innings i
            join fetch i.match m
            join fetch d.batter b
            join fetch d.bowler bw
            where m.status = :status
            """)
    List<Delivery> findCompletedMatchDeliveries(
            @Param("status") MatchStatus status
    );

    @Query("""
            select d
            from Delivery d
            join fetch d.innings i
            join fetch i.match m
            join fetch d.batter b
            join fetch d.bowler bw
            where m.status = :status
            and m.series.id = :seriesId
            """)
    List<Delivery> findSeriesCompletedMatchDeliveries(
            @Param("status") MatchStatus status,
            @Param("seriesId") Long seriesId
    );

}
