package com.cricklocal.dto;

public record PlayerAwardCandidateResponse(
        Long playerId,
        String playerName,
        Integer battingRuns,
        Integer ballsFaced,
        Integer fours,
        Integer sixes,
        Integer wickets,
        Integer runsConceded,
        Integer ballsBowled,
        Integer maidens,
        Integer catches,
        Integer runOuts,
        Integer stumpings,
        Double recommendationScore
) {}
