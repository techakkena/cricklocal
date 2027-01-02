package com.cricklocal.dto;

public record PublicRosterPlayerResponse(
        String displayName,
        Integer jerseyNumber,
        boolean captain
) {
}
