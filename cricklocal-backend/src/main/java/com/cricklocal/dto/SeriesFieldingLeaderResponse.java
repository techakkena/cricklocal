package com.cricklocal.dto;

public record SeriesFieldingLeaderResponse(
        Long rank,
        Long playerId,
        String playerName,
        Long dismissals,
        Long catches,
        Long runOuts,
        Long stumpings
) {}