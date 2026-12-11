package com.cricklocal.dto;

import com.cricklocal.enums.MatchFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateSeriesFixtureRequest(

        @NotNull
        @Min(1)
        Integer fixtureNumber,

        @NotNull
        Long stageId,

        @Size(max = 150)
        String name,

        @NotNull
        MatchFormat format,

        @NotNull
        @Min(1)
        Integer totalOvers,

        @NotNull
        @Min(1)
        Integer maxPlayersPerTeam,

        Instant scheduledAt,

        @Size(max = 150)
        String venue,

        @NotNull
        @Valid
        FixtureParticipantRequest teamA,

        @NotNull
        @Valid
        FixtureParticipantRequest teamB
) {
}