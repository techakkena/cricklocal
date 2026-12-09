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

export function getPublicSeriesDetails(
  token: string,
): Promise<SeriesDetailsResponse> {
  return apiGet<SeriesDetailsResponse>(
    `/api/series/public/${encodeURIComponent(token)}`,
  );
}


