package com.cricklocal.dto;

import com.cricklocal.enums.MatchFormat;

import java.time.Instant;
import java.util.List;

public record SeriesFixtureResponse(
        Long id,
        Long seriesId,
        Integer fixtureNumber,
        Long stageId,
        Integer stageNumber,
        String stageName,
        String name,
        MatchFormat format,
        Integer totalOvers,
        Integer maxPlayersPerTeam,
        Instant scheduledAt,
        String venue,
        Long matchId,
        List<SeriesFixtureSlotResponse> participants
) {
}