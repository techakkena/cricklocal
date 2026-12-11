package com.cricklocal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record UpdateSeriesDrawRequest(
        @NotEmpty(message = "Draw assignments are required")
        List<@Valid Assignment> assignments
) {
    public record Assignment(
            @NotNull(message = "Team ID is required")
            @Positive
            Long teamId,

            @NotNull(message = "Draw number is required")
            @Positive
            Integer drawNumber
    ) {
    }
}