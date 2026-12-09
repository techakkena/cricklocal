package com.cricklocal.dto;

public record SeriesBattingLeaderResponse(
        Long rank,
        Long playerId,
        String playerName,
        Long runs,
        Long ballsFaced,
        Long fours,
        Long sixes
) {}