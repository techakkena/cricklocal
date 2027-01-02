package com.cricklocal.dto;

import jakarta.validation.constraints.NotNull;

public record CreateSeriesPlayerDraftPickRequest(
        @NotNull Long teamId,
        @NotNull Long playerId
) {
}
