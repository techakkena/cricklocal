import { apiDelete, apiGet, apiPost, apiPut } from "./apiClient";
import type {
  SeriesDetailsResponse,
  SeriesResponse,
} from "./types";

export interface CreateSeriesRequest {
  name: string;
  totalMatches: number;
  startDate: string;
  endDate?: string;
}

export type UpdateSeriesRequest = CreateSeriesRequest;

export interface AddTeamToSeriesRequest {
  teamId: number;
}

export interface AddPlayerToSeriesRequest {
  playerId: number;
}

export interface SeriesParticipationResponse {
  id: number;
  seriesId: number;
  playerId: number;
  playerName: string;
  active: boolean;
  createdAt: string;
}

export function getSeries(): Promise<SeriesResponse[]> {
  return apiGet<SeriesResponse[]>("/api/series");
}

export function getSeriesById(seriesId: number): Promise<SeriesResponse> {
  return apiGet<SeriesResponse>(`/api/series/${seriesId}`);
}

export function getSeriesDetails(
  seriesId: number,
): Promise<SeriesDetailsResponse> {
  return apiGet<SeriesDetailsResponse>(`/api/series/${seriesId}/details`);
}

export function createSeries(
  request: CreateSeriesRequest,
): Promise<SeriesResponse> {
  return apiPost<SeriesResponse>("/api/series", request);
}

export function updateSeries(
  seriesId: number,
  request: UpdateSeriesRequest,
): Promise<SeriesResponse> {
  return apiPut<SeriesResponse>(`/api/series/${seriesId}`, request);
}

export function deactivateSeries(seriesId: number): Promise<SeriesResponse> {
  return apiPost<SeriesResponse>(
    `/api/series/${seriesId}/deactivate`,
    {},
  );
}

export function addTeamToSeries(
  seriesId: number,
  request: AddTeamToSeriesRequest,
): Promise<SeriesResponse> {
  return apiPost<SeriesResponse>(
    `/api/series/${seriesId}/teams`,
    request,
  );
}

export function withdrawTeamFromSeries(
  seriesId: number,
  teamId: number,
): Promise<SeriesResponse> {
  return apiDelete<SeriesResponse>(
    `/api/series/${seriesId}/teams/${teamId}`,
  );
}

// Legacy series-player endpoints remain available for older clients.
// New player roster changes should be performed through Teams.
export function addPlayerToSeries(
  seriesId: number,
  request: AddPlayerToSeriesRequest,
): Promise<void> {
  return apiPost<void>(
    `/api/series/${seriesId}/players`,
    request,
  );
}

export function getSeriesParticipants(
  seriesId: number,
): Promise<SeriesParticipationResponse[]> {
  return apiGet<SeriesParticipationResponse[]>(
    `/api/series/${seriesId}/players`,
  );
}

export function removePlayerFromSeries(
  seriesId: number,
  playerId: number,
): Promise<void> {
  return apiDelete<void>(
    `/api/series/${seriesId}/players/${playerId}`,
  );
}

export interface SeriesPublicAccessResponse {
  seriesId: number;
  active: boolean;
  accessToken: string | null;
  createdAt: string | null;
}

export function getSeriesPublicAccess(
  seriesId: number,
): Promise<SeriesPublicAccessResponse> {
  return apiGet<SeriesPublicAccessResponse>(
    `/api/series/${seriesId}/public-access`,
  );
}

export function generateSeriesPublicAccess(
  seriesId: number,
): Promise<SeriesPublicAccessResponse> {
  return apiPost<SeriesPublicAccessResponse>(
    `/api/series/${seriesId}/public-access`,
    {},
  );
}

export function revokeSeriesPublicAccess(
  seriesId: number,
): Promise<void> {
  return apiDelete<void>(
    `/api/series/${seriesId}/public-access`,
  );
}

export interface PublicSeriesSearchResult {
  seriesId: number;
  seriesName: string;
  status: SeriesResponse["status"];
  startDate: string;
  endDate: string | null;
  accessToken: string;
  matchingMatches: {
    matchId: number;
    matchName: string;
    matchNumber: number | null;
    status: string;
    scheduledAt: string | null;
    venue: string | null;
  }[];
}

export function searchPublicSeries(
  query: string,
): Promise<PublicSeriesSearchResult[]> {
  return apiGet<PublicSeriesSearchResult[]>(
    `/api/series/discovery/search?q=${encodeURIComponent(query)}`,
  );
}

export function getPublicSeriesDetails(
  token: string,
): Promise<SeriesDetailsResponse> {
  return apiGet<SeriesDetailsResponse>(
    `/api/series/public/${encodeURIComponent(token)}`,
  );
}

export interface PublicTeamSquadPlayerResponse {
  playerId: number;
  displayName: string;
  jerseyNumber: number | null;
  captain: boolean;
  category: string;
}

export function getPublicTeamSquad(
  token: string,
  teamId: number,
): Promise<PublicTeamSquadPlayerResponse[]> {
  return apiGet<PublicTeamSquadPlayerResponse[]>(
    `/api/series/public/${encodeURIComponent(token)}/teams/${teamId}/squad`,
  );
}

export interface UpdateSeriesDrawRequest {
  assignments: {
    teamId: number;
    drawNumber: number;
  }[];
}

export function updateSeriesDraw(
  seriesId: number,
  request: UpdateSeriesDrawRequest,
): Promise<SeriesResponse> {
  return apiPut<SeriesResponse>(
    `/api/series/${seriesId}/draw`,
    request,
  );
}

// ============================================
// Dynamic Tournament Stages and Fixtures
// ============================================

export interface SeriesStageResponse {
  id: number;
  stageNumber: number;
  name: string;
}

export interface UpdateSeriesStagesRequest {
  stages: {
    id?: number | null;
    stageNumber: number;
    name: string;
  }[];
}

export interface TeamEntryStageResponse {
  seriesId: number;
  teamId: number;
  teamName: string;
  entryStageId: number;
  entryStageNumber: number;
  entryStageName: string;
}

export type FixtureParticipantType =
  | "DRAW_TEAM"
  | "TBD"
  | "MATCH_WINNER"
  | "MATCH_LOSER"
  | "DRAW_POOL";

export type FixtureSourceOutcome = "WINNER" | "LOSER";

export interface FixtureDrawPoolOptionRequest {
  sourceFixtureNumber: number;
  outcome: FixtureSourceOutcome;
}

export interface FixtureParticipantRequest {
  type: FixtureParticipantType;
  drawNumber?: number;
  sourceFixtureNumber?: number;
  drawPoolOptions?: FixtureDrawPoolOptionRequest[];
}

export interface CreateSeriesFixtureRequest {
  fixtureNumber: number;
  stageId: number;
  name?: string;
  format: string;
  totalOvers: number;
  maxPlayersPerTeam: number;
  scheduledAt?: string | null;
  venue?: string | null;
  teamA: FixtureParticipantRequest;
  teamB: FixtureParticipantRequest;
}

export interface FixtureDrawPoolOptionResponse {
  id: number;
  sourceFixtureId: number;
  sourceFixtureNumber: number;
  outcome: FixtureSourceOutcome;
}

export interface SeriesFixtureSlotResponse {
  id: number;
  side: "TEAM_A" | "TEAM_B";
  type: FixtureParticipantType;
  teamId: number | null;
  teamName: string | null;
  sourceFixtureId: number | null;
  sourceFixtureNumber: number | null;
  sourceOutcome: FixtureSourceOutcome | null;
  drawConfirmed: boolean;
  drawPoolOptions: FixtureDrawPoolOptionResponse[];
}

export interface SeriesFixtureResponse {
  id: number;
  seriesId: number;
  fixtureNumber: number;
  stageId: number;
  stageNumber: number;
  stageName: string;
  name: string;
  format: string;
  totalOvers: number;
  maxPlayersPerTeam: number;
  scheduledAt: string | null;
  venue: string | null;
  matchId: number | null;
  participants: SeriesFixtureSlotResponse[];
}

export interface UpdateSeriesFixtureScheduleRequest {
  scheduledAt: string;
  venue?: string | null;
}

export interface ConfirmFixtureDrawSelectionRequest {
  drawPoolOptionId: number;
}

// Get tournament stages
export function getSeriesStages(
  seriesId: number,
): Promise<SeriesStageResponse[]> {
  return apiGet<SeriesStageResponse[]>(
    `/api/series/${seriesId}/stages`,
  );
}

// Create or update tournament stages
export function updateSeriesStages(
  seriesId: number,
  request: UpdateSeriesStagesRequest,
): Promise<SeriesStageResponse[]> {
  return apiPut<SeriesStageResponse[]>(
    `/api/series/${seriesId}/stages`,
    request,
  );
}

// Change a participating team's entry stage
export function updateTeamEntryStage(
  seriesId: number,
  teamId: number,
  stageId: number,
): Promise<TeamEntryStageResponse> {
  return apiPut<TeamEntryStageResponse>(
    `/api/series/${seriesId}/teams/${teamId}/entry-stage`,
    { stageId },
  );
}

// Get all tournament fixtures
export function getSeriesFixtures(
  seriesId: number,
): Promise<SeriesFixtureResponse[]> {
  return apiGet<SeriesFixtureResponse[]>(
    `/api/series/${seriesId}/fixtures`,
  );
}

// Get one tournament fixture
export function getSeriesFixture(
  seriesId: number,
  fixtureId: number,
): Promise<SeriesFixtureResponse> {
  return apiGet<SeriesFixtureResponse>(
    `/api/series/${seriesId}/fixtures/${fixtureId}`,
  );
}

// Create a tournament fixture
export function createSeriesFixture(
  seriesId: number,
  request: CreateSeriesFixtureRequest,
): Promise<SeriesFixtureResponse> {
  return apiPost<SeriesFixtureResponse>(
    `/api/series/${seriesId}/fixtures`,
    request,
  );
}

// Update fixture schedule and venue
export function updateSeriesFixtureSchedule(
  seriesId: number,
  fixtureId: number,
  request: UpdateSeriesFixtureScheduleRequest,
): Promise<SeriesFixtureResponse> {
  return apiPut<SeriesFixtureResponse>(
    `/api/series/${seriesId}/fixtures/${fixtureId}/schedule`,
    request,
  );
}

// Confirm a draw-pool participant
export function confirmFixtureDrawSelection(
  seriesId: number,
  fixtureId: number,
  slotId: number,
  drawPoolOptionId: number,
): Promise<SeriesFixtureResponse> {
  return apiPost<SeriesFixtureResponse>(
    `/api/series/${seriesId}/fixtures/${fixtureId}/slots/${slotId}/confirm-draw`,
    { drawPoolOptionId },
  );
}


export interface SeriesPlayerDraftPlayer {
  playerId: number;
  playerName: string;
  category: string;
  jerseyNumber: number | null;
  captain: boolean;
}

export interface SeriesPlayerDraftTeam {
  teamId: number;
  teamName: string;
  shortName: string;
  captainName: string;
  playerCount: number;
  playersPerTeam: number;
  players: SeriesPlayerDraftPlayer[];
}

export interface SeriesPlayerDraftPick {
  pickNumber: number;
  teamId: number;
  teamName: string;
  playerId: number;
  playerName: string;
  category: string;
}

export interface SeriesPlayerDraftResponse {
  seriesId: number;
  configured: boolean;
  finalized: boolean;
  playersPerTeam: number | null;
  teamAId: number | null;
  teamBId: number | null;
  firstPickTeamId: number | null;
  nextPickTeamId: number | null;
  nextPickTeamName: string | null;
  teams: SeriesPlayerDraftTeam[];
  availablePlayers: SeriesPlayerDraftPlayer[];
  picks: SeriesPlayerDraftPick[];
}

export interface ConfigureSeriesPlayerDraftRequest {
  teamAId: number;
  teamBId: number;
  playersPerTeam: number;
  firstPickTeamId: number;
}

export function getSeriesPlayerDraft(
  seriesId: number,
): Promise<SeriesPlayerDraftResponse> {
  return apiGet<SeriesPlayerDraftResponse>(
    `/api/series/${seriesId}/player-draft`,
  );
}

export function configureSeriesPlayerDraft(
  seriesId: number,
  request: ConfigureSeriesPlayerDraftRequest,
): Promise<SeriesPlayerDraftResponse> {
  return apiPut<SeriesPlayerDraftResponse>(
    `/api/series/${seriesId}/player-draft`,
    request,
  );
}

export function createSeriesPlayerDraftPick(
  seriesId: number,
  teamId: number,
  playerId: number,
): Promise<SeriesPlayerDraftResponse> {
  return apiPost<SeriesPlayerDraftResponse>(
    `/api/series/${seriesId}/player-draft/picks`,
    { teamId, playerId },
  );
}

export function undoLastSeriesPlayerDraftPick(
  seriesId: number,
): Promise<SeriesPlayerDraftResponse> {
  return apiDelete<SeriesPlayerDraftResponse>(
    `/api/series/${seriesId}/player-draft/picks/last`,
  );
}

export function finalizeSeriesPlayerDraft(
  seriesId: number,
): Promise<SeriesPlayerDraftResponse> {
  return apiPost<SeriesPlayerDraftResponse>(
    `/api/series/${seriesId}/player-draft/finalize`,
    {},
  );
}

export function getPublicSeriesPlayerDraft(
  token: string,
): Promise<SeriesPlayerDraftResponse> {
  return apiGet<SeriesPlayerDraftResponse>(
    `/api/series/public/${encodeURIComponent(token)}/player-draft`,
  );
}
