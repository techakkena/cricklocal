package com.cricklocal.service;

import com.cricklocal.dto.LeaderboardEntryResponse;
import com.cricklocal.dto.LeaderboardResponse;
import com.cricklocal.dto.LeaderboardDetailsResponse;
import com.cricklocal.dto.LeaderboardDetailsResponse.PlayerStatisticsEntry;
import com.cricklocal.entity.BattingInnings;
import com.cricklocal.entity.BowlingInnings;
import com.cricklocal.entity.Delivery;
import com.cricklocal.entity.FieldingEvent;
import com.cricklocal.entity.Player;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.WicketType;
import com.cricklocal.repository.BattingInningsRepository;
import com.cricklocal.repository.BowlingInningsRepository;
import com.cricklocal.repository.DeliveryRepository;
import com.cricklocal.repository.FieldingEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
public class LeaderboardService {

    private final BattingInningsRepository battingInningsRepository;
    private final BowlingInningsRepository bowlingInningsRepository;
    private final DeliveryRepository deliveryRepository;
    private final FieldingEventRepository fieldingEventRepository;

    public LeaderboardService(
            BattingInningsRepository battingInningsRepository,
            BowlingInningsRepository bowlingInningsRepository,
            DeliveryRepository deliveryRepository,
            FieldingEventRepository fieldingEventRepository) {

        this.battingInningsRepository = battingInningsRepository;
        this.bowlingInningsRepository = bowlingInningsRepository;
        this.deliveryRepository = deliveryRepository;
        this.fieldingEventRepository = fieldingEventRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getTopRunScorers() {

        List<Object[]> rows =
                battingInningsRepository.findTopRunScorers(
                        MatchStatus.COMPLETED);

        List<LeaderboardEntryResponse> entries =
                new ArrayList<>();

        long rank = 1;

        for (Object[] row : rows) {

            LeaderboardEntryResponse entry =
                    new LeaderboardEntryResponse();

            entry.setRank(rank++);
            entry.setPlayerId(((Number) row[0]).longValue());
            entry.setPlayerName((String) row[1]);
            entry.setPrimaryValue(((Number) row[2]).longValue());
            entry.setSecondaryValue(((Number) row[4]).longValue());

            entries.add(entry);
        }

        LeaderboardResponse response =
                new LeaderboardResponse();

        response.setCategory("TOP_RUN_SCORERS");
        response.setEntries(entries);

        return response;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getTopWicketTakers() {

        List<Object[]> rows =
                bowlingInningsRepository.findTopWicketTakers(
                        MatchStatus.COMPLETED);

        List<LeaderboardEntryResponse> entries =
                new ArrayList<>();

        long rank = 1;

        for (Object[] row : rows) {

            LeaderboardEntryResponse entry =
                    new LeaderboardEntryResponse();

            entry.setRank(rank++);
            entry.setPlayerId(((Number) row[0]).longValue());
            entry.setPlayerName((String) row[1]);
            entry.setPrimaryValue(((Number) row[2]).longValue());
            entry.setSecondaryValue(((Number) row[5]).longValue());

            entries.add(entry);
        }

        LeaderboardResponse response =
                new LeaderboardResponse();

        response.setCategory("TOP_WICKET_TAKERS");
        response.setEntries(entries);

        return response;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponse getTopFieldingPlayers() {

        List<Object[]> rows =
                fieldingEventRepository.findTopFieldingPlayers(
                        MatchStatus.COMPLETED);

        List<LeaderboardEntryResponse> entries =
                new ArrayList<>();

        long rank = 1;

        for (Object[] row : rows) {

            LeaderboardEntryResponse entry =
                    new LeaderboardEntryResponse();

            entry.setRank(rank++);
            entry.setPlayerId(((Number) row[0]).longValue());
            entry.setPlayerName((String) row[1]);
            entry.setPrimaryValue(((Number) row[2]).longValue());
            entry.setSecondaryValue(((Number) row[3]).longValue());

            entries.add(entry);
        }

        LeaderboardResponse response =
                new LeaderboardResponse();

        response.setCategory("TOP_FIELDING_PLAYERS");
        response.setEntries(entries);

        return response;
    }

    @Transactional(readOnly = true)
    public LeaderboardDetailsResponse getDetailedStatistics() {
        return getDetailedStatistics(null);
    }

    @Transactional(readOnly = true)
    public LeaderboardDetailsResponse getDetailedStatistics(Long seriesId) {
        Map<Long, PlayerStatsAccumulator> accumulators = new HashMap<>();

        List<BattingInnings> battingRows = seriesId == null
                ? battingInningsRepository.findAllCompletedMatchBatting(MatchStatus.COMPLETED)
                : battingInningsRepository.findSeriesCompletedMatchBatting(
                        MatchStatus.COMPLETED, seriesId);

        for (BattingInnings row : battingRows) {
            Player player = row.getPlayer();
            PlayerStatsAccumulator stats = getOrCreate(accumulators, player);
            Long matchId = row.getInnings().getMatch().getId();
            if (matchId != null) {
                stats.battingMatchIds.add(matchId);
            }

            stats.battingInnings++;
            stats.runs += value(row.getRuns());
            stats.ballsFaced += value(row.getBallsFaced());
            stats.fours += value(row.getFours());
            stats.sixes += value(row.getSixes());
            stats.dotBalls += value(row.getDots());

            if (Boolean.TRUE.equals(row.getDismissed())) {
                stats.battingDismissals++;
                addDismissalType(stats.battingDismissalTypes, row.getDismissalType());
            } else {
                stats.battingNotOuts++;
            }
        }

        List<BowlingInnings> bowlingRows = seriesId == null
                ? bowlingInningsRepository.findAllCompletedMatchBowling(MatchStatus.COMPLETED)
                : bowlingInningsRepository.findSeriesCompletedMatchBowling(
                        MatchStatus.COMPLETED, seriesId);

        for (BowlingInnings row : bowlingRows) {
            Player player = row.getPlayer();
            PlayerStatsAccumulator stats = getOrCreate(accumulators, player);
            Long matchId = row.getInnings().getMatch().getId();
            if (matchId != null) {
                stats.bowlingMatchIds.add(matchId);
            }

            stats.bowlingInnings++;
            stats.ballsBowled += value(row.getBallsBowled());
            stats.runsConceded += value(row.getRunsConceded());
            stats.wickets += value(row.getWickets());
            stats.maidens += value(row.getMaidens());
            stats.foursConceded += value(row.getFoursConceded());
            stats.sixesConceded += value(row.getSixesConceded());
            stats.wides += value(row.getWides());
            stats.noBalls += value(row.getNoBalls());
        }

        List<Delivery> completedDeliveries = seriesId == null
                ? deliveryRepository.findCompletedMatchDeliveries(MatchStatus.COMPLETED)
                : deliveryRepository.findSeriesCompletedMatchDeliveries(
                        MatchStatus.COMPLETED, seriesId);

        for (Delivery delivery : completedDeliveries) {
            Player batter = delivery.getBatter();
            if (batter != null) {
                PlayerStatsAccumulator battingStats = getOrCreate(accumulators, batter);
                int runsOffBat = value(delivery.getRunsOffBat());
                if (runsOffBat == 1) {
                    battingStats.singles++;
                } else if (runsOffBat == 2) {
                    battingStats.doubles++;
                } else if (runsOffBat == 3) {
                    battingStats.triples++;
                }
            }

            WicketType wicketType = delivery.getWicketType();
            if (Boolean.TRUE.equals(delivery.getWicket())
                    && isBowlerCreditedWicket(wicketType)
                    && delivery.getBowler() != null) {
                PlayerStatsAccumulator bowlingStats =
                        getOrCreate(accumulators, delivery.getBowler());
                addDismissalType(
                        bowlingStats.bowlingDismissalTypes,
                        wicketType.name()
                );
            }
        }

        List<FieldingEvent> fieldingEvents = seriesId == null
                ? fieldingEventRepository.findAllCompletedMatchFielding(MatchStatus.COMPLETED)
                : fieldingEventRepository.findSeriesCompletedMatchFielding(
                        MatchStatus.COMPLETED, seriesId);

        for (FieldingEvent event : fieldingEvents) {
            Player fielder = event.getFielder();
            if (fielder == null) {
                continue;
            }

            PlayerStatsAccumulator stats = getOrCreate(accumulators, fielder);
            Long matchId = event.getInnings().getMatch().getId();
            if (matchId != null) {
                stats.fieldingMatchIds.add(matchId);
            }

            stats.fieldingDismissals++;
            WicketType wicketType = event.getWicketType();
            if (wicketType != null) {
                addDismissalType(stats.fieldingDismissalTypes, wicketType.name());
                switch (wicketType) {
                    case CAUGHT -> stats.catches++;
                    case RUN_OUT -> stats.runOuts++;
                    case STUMPED -> stats.stumpings++;
                    default -> {
                        // Other recorded dismissal involvement is shown separately.
                    }
                }
            }
        }

        List<PlayerStatisticsEntry> entries = accumulators.values().stream()
                .map(PlayerStatsAccumulator::toResponse)
                .sorted(Comparator.comparing(
                        PlayerStatisticsEntry::playerName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                ))
                .toList();

        return new LeaderboardDetailsResponse(entries);
    }

    private static PlayerStatsAccumulator getOrCreate(
            Map<Long, PlayerStatsAccumulator> accumulators,
            Player player) {
        return accumulators.computeIfAbsent(
                player.getId(),
                ignored -> new PlayerStatsAccumulator(
                        player.getId(),
                        player.getDisplayName()
                )
        );
    }

    private static int value(Integer number) {
        return number == null ? 0 : number;
    }

    private static void addDismissalType(Map<String, Long> counts, String type) {
        if (type == null || type.isBlank()) {
            return;
        }
        counts.merge(type.trim().toUpperCase(), 1L, Long::sum);
    }

    private static boolean isBowlerCreditedWicket(WicketType wicketType) {
        if (wicketType == null) {
            return false;
        }
        return switch (wicketType) {
            case BOWLED, CAUGHT, LBW, STUMPED, HIT_WICKET -> true;
            case RUN_OUT, RETIRED_HURT, RETIRED_OUT, OBSTRUCTING_FIELD -> false;
        };
    }

    private static final class PlayerStatsAccumulator {
        private final Long playerId;
        private final String playerName;

        private final Set<Long> battingMatchIds = new HashSet<>();
        private final Set<Long> bowlingMatchIds = new HashSet<>();
        private final Set<Long> fieldingMatchIds = new HashSet<>();

        private long battingInnings;
        private long runs;
        private long ballsFaced;
        private long singles;
        private long doubles;
        private long triples;
        private long fours;
        private long sixes;
        private long dotBalls;
        private long battingDismissals;
        private long battingNotOuts;
        private final Map<String, Long> battingDismissalTypes = new TreeMap<>();

        private long bowlingInnings;
        private long ballsBowled;
        private long runsConceded;
        private long wickets;
        private long maidens;
        private long foursConceded;
        private long sixesConceded;
        private long wides;
        private long noBalls;
        private final Map<String, Long> bowlingDismissalTypes = new TreeMap<>();

        private long fieldingDismissals;
        private long catches;
        private long runOuts;
        private long stumpings;
        private final Map<String, Long> fieldingDismissalTypes = new TreeMap<>();

        private PlayerStatsAccumulator(Long playerId, String playerName) {
            this.playerId = playerId;
            this.playerName = playerName;
        }

        private PlayerStatisticsEntry toResponse() {
            double battingAverage = battingDismissals == 0
                    ? 0.0
                    : runs / (double) battingDismissals;
            double strikeRate = ballsFaced == 0
                    ? 0.0
                    : runs * 100.0 / ballsFaced;
            double economy = ballsBowled == 0
                    ? 0.0
                    : runsConceded * 6.0 / ballsBowled;
            double bowlingAverage = wickets == 0
                    ? 0.0
                    : runsConceded / (double) wickets;
            double bowlingStrikeRate = wickets == 0
                    ? 0.0
                    : ballsBowled / (double) wickets;
            long otherDismissals = Math.max(
                    0L,
                    fieldingDismissals - catches - runOuts - stumpings
            );

            return new PlayerStatisticsEntry(
                    playerId,
                    playerName,
                    new LeaderboardDetailsResponse.BattingStatistics(
                            battingMatchIds.size(),
                            battingInnings,
                            runs,
                            ballsFaced,
                            singles,
                            doubles,
                            triples,
                            fours,
                            sixes,
                            dotBalls,
                            battingDismissals,
                            battingNotOuts,
                            battingAverage,
                            strikeRate,
                            new LinkedHashMap<>(battingDismissalTypes)
                    ),
                    new LeaderboardDetailsResponse.BowlingStatistics(
                            bowlingMatchIds.size(),
                            bowlingInnings,
                            ballsBowled,
                            runsConceded,
                            wickets,
                            maidens,
                            foursConceded,
                            sixesConceded,
                            wides,
                            noBalls,
                            economy,
                            bowlingAverage,
                            bowlingStrikeRate,
                            new LinkedHashMap<>(bowlingDismissalTypes)
                    ),
                    new LeaderboardDetailsResponse.FieldingStatistics(
                            fieldingMatchIds.size(),
                            fieldingDismissals,
                            catches,
                            runOuts,
                            stumpings,
                            otherDismissals,
                            new LinkedHashMap<>(fieldingDismissalTypes)
                    )
            );
        }
    }

}
