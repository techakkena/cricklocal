package com.cricklocal.dto;

import java.util.List;

public record SeriesPlayerDraftResponse(
        Long seriesId,
        boolean configured,
        boolean finalized,
        Integer playersPerTeam,
        Long teamAId,
        Long teamBId,
        Long firstPickTeamId,
        Long nextPickTeamId,
        String nextPickTeamName,
        List<DraftTeam> teams,
        List<DraftPlayer> availablePlayers,
        List<DraftPick> picks
) {
    public record DraftTeam(
            Long teamId,
            String teamName,
            String shortName,
            String captainName,
            int playerCount,
            int playersPerTeam,
            List<DraftPlayer> players
    ) {
    }

    public record DraftPlayer(
            Long playerId,
            String playerName,
            String category,
            Integer jerseyNumber,
            boolean captain
    ) {
    }

    public record DraftPick(
            int pickNumber,
            Long teamId,
            String teamName,
            Long playerId,
            String playerName,
            String category
    ) {
    }
}
