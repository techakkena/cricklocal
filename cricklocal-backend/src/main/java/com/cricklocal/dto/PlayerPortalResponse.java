package com.cricklocal.dto;

import java.util.List;

public record PlayerPortalResponse(
        PlayerResponse profile,
        List<PlayerTeamPortalResponse> teams,
        List<MatchResponse> matches,
        List<SeriesResponse> series,
        PlayerPerformanceSummaryResponse performance,
        List<PlayerMatchPerformanceResponse> recentPerformances
) {
}
