package com.cricklocal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateSeriesStagesRequest(

        @NotEmpty(message = "At least one tournament stage is required")
        List<@Valid StageRequest> stages

) {
    public record StageRequest(

            Long id,

            @NotNull(message = "Stage number is required")
            @Positive(message = "Stage number must be positive")
            Integer stageNumber,

            @NotBlank(message = "Stage name is required")
            @Size(max = 80, message = "Stage name cannot exceed 80 characters")
            String name

    ) {}
}