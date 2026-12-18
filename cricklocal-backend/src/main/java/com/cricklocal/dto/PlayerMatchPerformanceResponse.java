package com.cricklocal.dto;

import java.time.Instant;

public record PlayerMatchPerformanceResponse(
        Long matchId,
        String matchName,
        Instant matchDate,
        String teamName,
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
