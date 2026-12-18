package com.cricklocal.dto;

import java.util.List;

public record PlayerTeamPortalResponse(
        Long teamId,
        String teamName,
        String shortName,
        String city,
        Integer jerseyNumber,
        boolean captain,
        List<PlayerRosterMemberResponse> roster
) {
}
