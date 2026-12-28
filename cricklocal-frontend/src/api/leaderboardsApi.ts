import { apiGet } from "./apiClient";
import type { LeaderboardResponse } from "./types";

export type LeaderboardKind = "batting" | "bowling" | "fielding";

const leaderboardPaths: Record<LeaderboardKind, string> = {
  batting: "/api/leaderboards/top-runs",
  bowling: "/api/leaderboards/top-wickets",
  fielding: "/api/leaderboards/top-fielding",
};

export function getLeaderboards(kind: LeaderboardKind): Promise<LeaderboardResponse> {
  return apiGet<LeaderboardResponse>(leaderboardPaths[kind]);
}
