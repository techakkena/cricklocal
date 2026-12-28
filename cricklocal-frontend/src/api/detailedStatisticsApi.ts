import { apiGet } from "./apiClient";
import type { DetailedLeaderboardResponse } from "./types";

export function getDetailedLeaderboardStatistics(): Promise<DetailedLeaderboardResponse> {
  return apiGet<DetailedLeaderboardResponse>("/api/leaderboards/details");
}
