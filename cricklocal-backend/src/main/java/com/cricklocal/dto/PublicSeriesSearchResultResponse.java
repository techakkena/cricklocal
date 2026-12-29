package com.cricklocal.dto;

import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PublicSeriesSearchResultResponse(
        Long seriesId,
        String seriesName,
        SeriesStatus status,
        LocalDate startDate,
        LocalDate endDate,
        String accessToken,
        List<MatchSearchResult> matchingMatches
) {
    public record MatchSearchResult(
            Long matchId,
            String matchName,
            Integer matchNumber,
            MatchStatus status,
            Instant scheduledAt,
            String venue
    ) {}
}