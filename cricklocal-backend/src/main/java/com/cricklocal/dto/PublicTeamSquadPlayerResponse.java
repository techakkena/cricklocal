package com.cricklocal.dto;

public record PublicTeamSquadPlayerResponse(
        Long playerId,
        String displayName,
        Integer jerseyNumber,
        boolean captain,
        String category
) {
}
