package com.cricklocal.dto;

import com.cricklocal.enums.FixtureParticipantType;
import com.cricklocal.enums.FixtureSourceOutcome;
import com.cricklocal.enums.MatchTeamSide;

import java.util.List;

public record SeriesFixtureSlotResponse(
        Long id,
        MatchTeamSide side,
        FixtureParticipantType type,
        Long teamId,
        String teamName,
        Long sourceFixtureId,
        Integer sourceFixtureNumber,
        FixtureSourceOutcome sourceOutcome,
        boolean drawConfirmed,
        List<FixtureDrawPoolOptionResponse> drawPoolOptions
) {
}