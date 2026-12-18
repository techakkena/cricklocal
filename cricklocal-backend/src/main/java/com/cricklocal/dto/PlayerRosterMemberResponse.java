package com.cricklocal.dto;

public record PlayerRosterMemberResponse(
        Long playerId,
        String playerName,
        Integer jerseyNumber,
        String playerRole,
        boolean captain
) {
}
