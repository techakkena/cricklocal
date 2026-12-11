package com.cricklocal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateTeamEntryStageRequest(

        @NotNull(message = "Entry stage ID is required")
        @Positive(message = "Entry stage ID must be positive")
        Long stageId

) {}