import { apiGet } from "./apiClient";
import type { DetailedLeaderboardResponse } from "./types";

export function getDetailedLeaderboardStatistics(
  seriesId?: number,
): Promise<DetailedLeaderboardResponse> {
  const path = seriesId == null
    ? "/api/leaderboards/details"
    : `/api/leaderboards/details?seriesId=${encodeURIComponent(seriesId)}`;

  return apiGet<DetailedLeaderboardResponse>(path);
}
