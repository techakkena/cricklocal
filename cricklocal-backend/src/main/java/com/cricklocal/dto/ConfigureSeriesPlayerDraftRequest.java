package com.cricklocal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ConfigureSeriesPlayerDraftRequest(
        @NotNull Long teamAId,
        @NotNull Long teamBId,
        @NotNull @Min(2) @Max(30) Integer playersPerTeam,
        @NotNull Long firstPickTeamId
) {
}
