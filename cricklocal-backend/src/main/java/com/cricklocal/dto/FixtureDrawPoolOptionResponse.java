package com.cricklocal.dto;

import com.cricklocal.enums.FixtureSourceOutcome;

public record FixtureDrawPoolOptionResponse(
        Long id,
        Long sourceFixtureId,
        Integer sourceFixtureNumber,
        FixtureSourceOutcome outcome
) {
}