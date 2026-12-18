package com.cricklocal.service;

import com.cricklocal.entity.BattingInnings;
import com.cricklocal.entity.BowlingInnings;
import com.cricklocal.entity.Delivery;
import com.cricklocal.entity.Innings;
import com.cricklocal.entity.InningsState;
import com.cricklocal.entity.Player;
import com.cricklocal.enums.ExtraType;
import com.cricklocal.enums.WicketType;
import com.cricklocal.repository.BattingInningsRepository;
import com.cricklocal.repository.BowlingInningsRepository;
import com.cricklocal.repository.DeliveryRepository;
import com.cricklocal.repository.InningsStateRepository;
import org.springframework.stereotype.Service;
import com.cricklocal.entity.FallOfWicket;
import com.cricklocal.repository.FallOfWicketRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class StatisticsRebuildService {

    private final DeliveryRepository deliveryRepository;
    private final BattingInningsRepository battingInningsRepository;
    private final BowlingInningsRepository bowlingInningsRepository;
    private final FallOfWicketRepository fallOfWicketRepository;
    private final InningsStateRepository inningsStateRepository;

    public StatisticsRebuildService(
            DeliveryRepository deliveryRepository,
            BattingInningsRepository battingInningsRepository,
            BowlingInningsRepository bowlingInningsRepository,
            FallOfWicketRepository fallOfWicketRepository,
            InningsStateRepository inningsStateRepository) {

        this.deliveryRepository = deliveryRepository;
        this.battingInningsRepository = battingInningsRepository;
        this.bowlingInningsRepository = bowlingInningsRepository;
        this.fallOfWicketRepository = fallOfWicketRepository;
        this.inningsStateRepository = inningsStateRepository;
    }

    @Transactional
    public void rebuild(Innings innings) {

            List<Delivery> existingDeliveries =
                    deliveryRepository.findByInningsOrderByDeliveryNumberAsc(innings);

            // New retirements are stored on the batting row, so preserve their
            // current active status across a statistics rebuild.
            List<Player> activeRetiredHurtPlayers =
                    battingInningsRepository
                            .findByInningsOrderByBattingPositionAsc(innings)
                            .stream()
                            .filter(item ->
                                    !Boolean.TRUE.equals(item.getDismissed())
                                            && "RETIRED_HURT".equals(item.getDismissalType()))
                            .map(BattingInnings::getPlayer)
                            .toList();

            // Old versions stored retired hurt as a zero-run Delivery. Preserve
            // the current returned/retired state from the scorecard row instead
            // of re-marking every historical retirement as still active.
            Set<Long> legacyRetiredHurtPlayerIds = new HashSet<>();
            for (Delivery delivery : existingDeliveries) {
                if (Boolean.TRUE.equals(delivery.getWicket())
                        && delivery.getWicketType() == WicketType.RETIRED_HURT
                        && delivery.getDismissedPlayer() != null) {
                    legacyRetiredHurtPlayerIds.add(
                            delivery.getDismissedPlayer().getId());
                }
            }

            Set<Long> currentlyRetiredHurtPlayerIds = new HashSet<>();
            for (Player player : activeRetiredHurtPlayers) {
                currentlyRetiredHurtPlayerIds.add(player.getId());
            }

            Set<Long> returnedAfterLegacyRetirementIds = new HashSet<>();
            InningsState currentState = inningsStateRepository
                    .findByInnings(innings)
                    .orElse(null);

            // If a legacy-retired batter is already occupying either end,
            // they returned as the replacement on a wicket even if they have
            // not faced another ball yet.
            if (currentState != null) {
                if (currentState.getStriker() != null
                        && legacyRetiredHurtPlayerIds.contains(
                                currentState.getStriker().getId())) {
                    returnedAfterLegacyRetirementIds.add(
                            currentState.getStriker().getId());
                }
                if (currentState.getNonStriker() != null
                        && legacyRetiredHurtPlayerIds.contains(
                                currentState.getNonStriker().getId())) {
                    returnedAfterLegacyRetirementIds.add(
                            currentState.getNonStriker().getId());
                }
            }

            battingInningsRepository.deleteByInnings(innings);
            bowlingInningsRepository.deleteByInnings(innings);
            fallOfWicketRepository.deleteByInnings(innings);

            int runningScore = 0;
            int runningWickets = 0;

            for (Delivery delivery : existingDeliveries) {

                boolean retiredHurtEvent =
                        Boolean.TRUE.equals(delivery.getWicket())
                                && delivery.getWicketType() == WicketType.RETIRED_HURT;

                runningScore += delivery.getTotalRuns();

                if (!retiredHurtEvent) {
                    clearRetiredHurtOnReturn(innings, delivery);
                }

                rebuildBatting(innings, delivery);

                // A legacy retired-hurt row is not a delivery and must not
                // create or change bowling figures.
                if (!retiredHurtEvent) {
                    rebuildBowling(innings, delivery);
                }

                if (Boolean.TRUE.equals(delivery.getWicket())
                        && !retiredHurtEvent
                        && delivery.getDismissedPlayer() != null) {

                    runningWickets++;

                    FallOfWicket fallOfWicket =
                            new FallOfWicket();

                    fallOfWicket.setInnings(innings);
                    fallOfWicket.setWicketNumber(runningWickets);
                    fallOfWicket.setDismissedPlayer(
                            delivery.getDismissedPlayer());
                    fallOfWicket.setScore(runningScore);
                    fallOfWicket.setOverNumber(
                            delivery.getOverNumber());
                    fallOfWicket.setBallInOver(
                            delivery.getBallInOver());
                    fallOfWicket.setWicketType(
                            delivery.getWicketType());
                    fallOfWicket.setDelivery(delivery);

                    fallOfWicketRepository.save(fallOfWicket);
                }
            }

            // Old retirement rows can still exist in delivery history. If the
            // current scorecard had no active retired-hurt status for that
            // player, do not restore the temporary status just because the
            // old retirement delivery was replayed.
            for (Long playerId : returnedAfterLegacyRetirementIds) {
                existingDeliveries.stream()
                        .map(Delivery::getDismissedPlayer)
                        .filter(player -> player != null
                                && player.getId().equals(playerId))
                        .findFirst()
                        .ifPresent(player ->
                                battingInningsRepository
                                        .findByInningsAndPlayer(innings, player)
                                        .ifPresent(batting -> {
                                            if (!Boolean.TRUE.equals(batting.getDismissed())
                                                    && "RETIRED_HURT".equals(
                                                            batting.getDismissalType())) {
                                                batting.setDismissalType(null);
                                                batting.setDismissedByPlayer(null);
                                                battingInningsRepository.save(batting);
                                            }
                                        }));
            }

            // Restore current status for retirements made without a delivery.
            for (Player player : activeRetiredHurtPlayers) {
                BattingInnings batting = battingInningsRepository
                        .findByInningsAndPlayer(innings, player)
                        .orElseGet(() -> createBattingRow(innings, player));

                if (!Boolean.TRUE.equals(batting.getDismissed())) {
                    batting.setDismissed(false);
                    batting.setDismissalType("RETIRED_HURT");
                    batting.setDismissedByPlayer(null);
                    battingInningsRepository.save(batting);
                }
            }
    }

    private BattingInnings createBattingRow(Innings innings, Player player) {
            BattingInnings batting = new BattingInnings();
            batting.setInnings(innings);
            batting.setPlayer(player);
            batting.setBattingPosition(
                    battingInningsRepository
                            .findByInningsOrderByBattingPositionAsc(innings)
                            .size() + 1);
            return batting;
    }

    private void clearRetiredHurtOnReturn(
            Innings innings,
            Delivery delivery) {

            clearRetiredHurtStatus(innings, delivery.getBatter());
            clearRetiredHurtStatus(innings, delivery.getNonStriker());
        }

    private void clearRetiredHurtStatus(Innings innings, Player player) {
            if (player == null) {
                return;
            }

            battingInningsRepository.findByInningsAndPlayer(innings, player)
                    .filter(item ->
                            !Boolean.TRUE.equals(item.getDismissed())
                                    && "RETIRED_HURT".equals(item.getDismissalType()))
                    .ifPresent(item -> {
                        item.setDismissalType(null);
                        battingInningsRepository.save(item);
                    });
    }

    private void rebuildBatting(
                Innings innings,
                Delivery delivery) {

            BattingInnings battingInnings =
                    battingInningsRepository
                            .findByInningsAndPlayer(
                                    innings,
                                    delivery.getBatter())
                            .orElseGet(() -> {

                                BattingInnings newBatting =
                                        new BattingInnings();

                                newBatting.setInnings(innings);
                                newBatting.setPlayer(
                                        delivery.getBatter());

                                newBatting.setBattingPosition(
                                        battingInningsRepository
                                                .findByInningsOrderByBattingPositionAsc(
                                                        innings)
                                                .size() + 1);

                                return newBatting;
                            });

            int runs = delivery.getRunsOffBat();

            battingInnings.setRuns(
                    battingInnings.getRuns() + runs);

            if (delivery.getLegalDelivery()
                    && delivery.getExtraType() == ExtraType.NONE) {

                battingInnings.setBallsFaced(
                        battingInnings.getBallsFaced() + 1);
            }

            if (runs == 4) {
                battingInnings.setFours(
                        battingInnings.getFours() + 1);
            }

            if (runs == 6) {
                battingInnings.setSixes(
                        battingInnings.getSixes() + 1);
            }

            if (delivery.getLegalDelivery()
                    && delivery.getExtraType() == ExtraType.NONE
                    && runs == 0) {

                battingInnings.setDots(
                        battingInnings.getDots() + 1);
            }

            if (Boolean.TRUE.equals(delivery.getWicket())
                    && delivery.getWicketType() == WicketType.RETIRED_HURT
                    && delivery.getDismissedPlayer() != null) {

                BattingInnings retiredBatting =
                        delivery.getDismissedPlayer().getId()
                                .equals(battingInnings.getPlayer().getId())
                                ? battingInnings
                                : battingInningsRepository
                                        .findByInningsAndPlayer(
                                                innings,
                                                delivery.getDismissedPlayer())
                                        .orElseGet(() ->
                                                createBattingRow(
                                                        innings,
                                                        delivery.getDismissedPlayer()));

                retiredBatting.setDismissed(false);
                retiredBatting.setDismissalType("RETIRED_HURT");
                retiredBatting.setDismissedByPlayer(null);
                battingInningsRepository.save(retiredBatting);

            } else if (Boolean.TRUE.equals(delivery.getWicket())
                    && delivery.getDismissedPlayer() != null) {

                BattingInnings dismissedBatting =
                        delivery.getDismissedPlayer().getId()
                                .equals(battingInnings.getPlayer().getId())
                                ? battingInnings
                                : battingInningsRepository
                                        .findByInningsAndPlayer(
                                                innings,
                                                delivery.getDismissedPlayer())
                                        .orElseGet(() ->
                                                createBattingRow(
                                                        innings,
                                                        delivery.getDismissedPlayer()));

                dismissedBatting.setDismissed(true);
                if (delivery.getWicketType() != null) {
                    dismissedBatting.setDismissalType(
                            delivery.getWicketType().name());
                }
                dismissedBatting.setDismissedByPlayer(delivery.getFielder());
                battingInningsRepository.save(dismissedBatting);
            }

            battingInningsRepository.save(battingInnings);
    }

    private void rebuildBowling(
                Innings innings,
                Delivery delivery) {

            if (Boolean.TRUE.equals(delivery.getWicket())
                    && delivery.getWicketType() == WicketType.RETIRED_HURT) {
                return;
            }

            BowlingInnings bowlingInnings =
                    bowlingInningsRepository
                            .findByInningsAndPlayer(
                                    innings,
                                    delivery.getBowler())
                            .orElseGet(() -> {

                                BowlingInnings newBowling =
                                        new BowlingInnings();

                                newBowling.setInnings(innings);
                                newBowling.setPlayer(
                                        delivery.getBowler());

                                return newBowling;
                            });

            int runsConceded = delivery.getRunsOffBat();

            // Byes and leg-byes are not charged to the bowler.
            if (delivery.getExtraType() != ExtraType.BYE
                    && delivery.getExtraType() != ExtraType.LEG_BYE) {

                runsConceded += delivery.getExtraRuns();
            }

            bowlingInnings.setRunsConceded(
                    bowlingInnings.getRunsConceded()
                            + runsConceded);

            // Only legal deliveries count as balls bowled.
            if (delivery.getLegalDelivery()) {

                int ballsBowled =
                        bowlingInnings.getBallsBowled() + 1;

                bowlingInnings.setBallsBowled(ballsBowled);
                bowlingInnings.setOvers(ballsBowled / 6);
            }

            if (delivery.getRunsOffBat() == 4) {
                bowlingInnings.setFoursConceded(
                        bowlingInnings.getFoursConceded() + 1);
            }

            if (delivery.getRunsOffBat() == 6) {
                bowlingInnings.setSixesConceded(
                        bowlingInnings.getSixesConceded() + 1);
            }

            if (delivery.getExtraType() == ExtraType.WIDE) {
                bowlingInnings.setWides(
                        bowlingInnings.getWides()
                                + delivery.getExtraRuns());
            }

            if (delivery.getExtraType() == ExtraType.NO_BALL) {
                bowlingInnings.setNoBalls(
                        bowlingInnings.getNoBalls() + 1);
            }

            if (Boolean.TRUE.equals(delivery.getWicket())) {

                WicketType wicketType =
                        delivery.getWicketType();

                if (wicketType == WicketType.BOWLED
                        || wicketType == WicketType.CAUGHT
                        || wicketType == WicketType.LBW
                        || wicketType == WicketType.STUMPED
                        || wicketType == WicketType.HIT_WICKET) {

                    bowlingInnings.setWickets(
                            bowlingInnings.getWickets() + 1);
                }
            }

            bowlingInningsRepository.save(bowlingInnings);
    }


}