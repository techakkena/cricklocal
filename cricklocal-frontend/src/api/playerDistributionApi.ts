import { apiDelete, apiGet, apiPost, apiPut } from "./apiClient";

export interface LivePlayerDistributionPick {
  pickNumber: number;
  side: "A" | "B";
  teamId: number;
  playerId: number;
  playerName: string;
  category: string;
  jerseyNumber: number;
}

export interface LivePlayerDistributionRemainingPlayer {
  playerId: number;
  playerName: string;
  category: string;
  jerseyNumber: number | null;
  teamNames: string[];
}

export interface PublicLivePlayerDistributionPlayer {
  playerName: string;
  category: string;
  jerseyNumber: number | null;
  teamNames: string[];
}

export interface LivePlayerDistributionTeamPlayer {
  playerId: number;
  playerName: string;
  category: string;
  jerseyNumber: number;
  captain: boolean;
}

export interface PublicLivePlayerDistributionTeamPlayer {
  playerName: string;
  category: string;
  jerseyNumber: number;
  captain: boolean;
}

export interface LivePlayerDistributionSnapshot {
  seriesId: number | null;
  teamAId: number | null;
  teamBId: number | null;
  captainAId: number | null;
  captainBId: number | null;
  seriesName: string;
  teamAName: string;
  teamBName: string;
  captainAName: string;
  captainBName: string;
  firstPickSide: "A" | "B";
  nextPickSide: "A" | "B";
  status: "LIVE" | "COMPLETED";
  playerListView: "UNREGISTERED" | "ALL";
  totalPlayerCount: number;
  picks: LivePlayerDistributionPick[];
  teamAPlayers: LivePlayerDistributionTeamPlayer[];
  teamBPlayers: LivePlayerDistributionTeamPlayer[];
  remainingPlayers: LivePlayerDistributionRemainingPlayer[];
}

export interface LivePlayerDistributionAccessResponse {
  active: boolean;
  accessToken: string | null;
  updatedAt: string | null;
  snapshot: LivePlayerDistributionSnapshot | null;
}

export interface PublicLivePlayerDistributionResponse extends Omit<
  LivePlayerDistributionSnapshot,
  "seriesId" | "teamAId" | "teamBId" | "captainAId" | "captainBId" | "picks" | "teamAPlayers" | "teamBPlayers" | "remainingPlayers"
> {
  teamAPlayers: PublicLivePlayerDistributionTeamPlayer[];
  teamBPlayers: PublicLivePlayerDistributionTeamPlayer[];
  remainingPlayers: PublicLivePlayerDistributionPlayer[];
  updatedAt: string;
}

export function getLivePlayerDistributionAccess(): Promise<LivePlayerDistributionAccessResponse> {
  return apiGet<LivePlayerDistributionAccessResponse>(
    "/api/player-distributions/live-access",
  );
}

export function startLivePlayerDistribution(
  snapshot: LivePlayerDistributionSnapshot,
): Promise<LivePlayerDistributionAccessResponse> {
  return apiPost<LivePlayerDistributionAccessResponse>(
    "/api/player-distributions/live-access",
    snapshot,
  );
}

export function updateLivePlayerDistribution(
  token: string,
  snapshot: LivePlayerDistributionSnapshot,
): Promise<LivePlayerDistributionAccessResponse> {
  return apiPut<LivePlayerDistributionAccessResponse>(
    "/api/player-distributions/live-access/" + encodeURIComponent(token),
    snapshot,
  );
}

export function revokeLivePlayerDistribution(): Promise<void> {
  return apiDelete<void>("/api/player-distributions/live-access");
}

export function getPublicLivePlayerDistribution(
  token: string,
): Promise<PublicLivePlayerDistributionResponse> {
  return apiGet<PublicLivePlayerDistributionResponse>(
    "/api/public/player-distributions/" + encodeURIComponent(token),
  );
}
