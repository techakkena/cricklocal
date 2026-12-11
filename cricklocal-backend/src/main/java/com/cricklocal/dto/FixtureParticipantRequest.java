package com.cricklocal.dto;

import com.cricklocal.enums.FixtureParticipantType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record FixtureParticipantRequest(

        @NotNull
        FixtureParticipantType type,

        Integer drawNumber,

        Integer sourceFixtureNumber,

        List<@Valid FixtureDrawPoolOptionRequest> drawPoolOptions
) {
}