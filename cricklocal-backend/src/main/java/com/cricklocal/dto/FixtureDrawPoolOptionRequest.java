package com.cricklocal.dto;

import com.cricklocal.enums.FixtureSourceOutcome;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record FixtureDrawPoolOptionRequest(

        @NotNull
        @Min(1)
        Integer sourceFixtureNumber,

        @NotNull
        FixtureSourceOutcome outcome
) {
}