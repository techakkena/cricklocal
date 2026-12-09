package com.cricklocal.dto;

public record SeriesBowlingLeaderResponse(
        Long rank,
        Long playerId,
        String playerName,
        Long wickets,
        Long runsConceded,
        Long ballsBowled,
        Long maidens
) {}