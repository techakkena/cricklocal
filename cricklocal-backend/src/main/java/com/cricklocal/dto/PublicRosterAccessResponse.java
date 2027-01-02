package com.cricklocal.dto;

import java.time.Instant;

public record PublicRosterAccessResponse(
        boolean active,
        String accessToken,
        Instant createdAt
) {
}
