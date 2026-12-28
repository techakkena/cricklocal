package com.cricklocal.dto;

import java.util.List;
import java.util.Map;

public record LeaderboardDetailsResponse(List<PlayerStatisticsEntry> entries) {

    public record PlayerStatisticsEntry(
            Long playerId,
            String playerName,
            BattingStatistics batting,
            BowlingStatistics bowling,
            FieldingStatistics fielding
    ) {
    }

    public record BattingStatistics(
            long matchesPlayed,
            long innings,
            long runs,
            long ballsFaced,
            long singles,
            long doubles,
            long triples,
            long fours,
            long sixes,
            long dotBalls,
            long dismissals,
            long notOuts,
            double average,
            double strikeRate,
            Map<String, Long> dismissalTypes
    ) {
    }

    public record BowlingStatistics(
            long matchesPlayed,
            long innings,
            long ballsBowled,
            long runsConceded,
            long wickets,
            long maidens,
            long foursConceded,
            long sixesConceded,
            long wides,
            long noBalls,
            double economy,
            double average,
            double strikeRate,
            Map<String, Long> dismissalTypes
    ) {
    }

    public record FieldingStatistics(
            long matchesPlayed,
            long dismissals,
            long catches,
            long runOuts,
            long stumpings,
            long otherDismissals,
            Map<String, Long> dismissalTypes
    ) {
    }
}
