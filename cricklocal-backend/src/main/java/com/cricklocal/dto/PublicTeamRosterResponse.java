package com.cricklocal.dto;

import java.util.List;

public record PublicTeamRosterResponse(
        String teamName,
        String shortName,
        String city,
        List<PublicRosterPlayerResponse> players
) {
}
