import { apiGet, apiPut } from "./apiClient";

export interface PlayerAwardCandidateResponse {
  playerId: number;
  playerName: string;
  battingRuns: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  wickets: number;
  runsConceded: number;
  ballsBowled: number;
  maidens: number;
  catches: number;
  runOuts: number;
  stumpings: number;
  recommendationScore: number;
}

export interface PlayerAwardResponse {
  playerId: number;
  playerName: string;
  photoUrl: string | null;
  reason: string | null;
  finalizedByName: string | null;
  finalizedAt: string;
}

export interface FinalizePlayerAwardRequest {
  playerId: number;
  reason?: string;
}

export function getMatchAwardCandidates(
  matchId: number,
): Promise<PlayerAwardCandidateResponse[]> {
  return apiGet<PlayerAwardCandidateResponse[]>(
    `/api/awards/matches/${matchId}/man-of-match/candidates`,
  );
}

export function finalizeManOfTheMatch(
  matchId: number,
  request: FinalizePlayerAwardRequest,
): Promise<PlayerAwardResponse> {
  return apiPut<PlayerAwardResponse>(
    `/api/awards/matches/${matchId}/man-of-match`,
    request,
  );
}

export function getSeriesAwardCandidates(
  seriesId: number,
): Promise<PlayerAwardCandidateResponse[]> {
  return apiGet<PlayerAwardCandidateResponse[]>(
    `/api/awards/series/${seriesId}/man-of-series/candidates`,
  );
}

export function finalizeManOfTheSeries(
  seriesId: number,
  request: FinalizePlayerAwardRequest,
): Promise<PlayerAwardResponse> {
  return apiPut<PlayerAwardResponse>(
    `/api/awards/series/${seriesId}/man-of-series`,
    request,
  );
}
