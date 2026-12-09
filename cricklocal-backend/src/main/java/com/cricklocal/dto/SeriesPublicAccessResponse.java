package com.cricklocal.dto;

import java.time.Instant;

public record SeriesPublicAccessResponse(
        Long seriesId,
        boolean active,
        String accessToken,
        Instant createdAt
) {}