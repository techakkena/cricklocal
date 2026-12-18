package com.cricklocal.dto;

public record PlayerPerformanceSummaryResponse(
        long matchesPlayed,
        long runs,
        long ballsFaced,
        long fours,
        long sixes,
        long wickets,
        long ballsBowled,
        long runsConceded,
        long catches,
        long runOuts,
        long stumpings
) {
}
