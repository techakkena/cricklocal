import { apiDelete, apiGet, apiPost, apiPostMultipart, apiPut } from "./apiClient";
import type {
  BattingStyle,
  BowlingStyle,
  PlayerResponse,
  PlayerRole,
} from "./types";

export interface CreatePlayerRequest {
  firstName: string;
  lastName?: string;
  displayName: string;
  phone?: string;
  battingStyle?: BattingStyle | null;
  bowlingStyle?: BowlingStyle | null;
  role?: PlayerRole | null;
}

export interface PlayerImportError {
  rowNumber: number;
  message: string;
}

export interface PlayerImportResponse {
  totalRows: number;
  createdRows: number;
  errors: PlayerImportError[];
}

export interface PlayerRegistrationRegenerateResponse {
  playerId: number;
  displayName: string;
  registrationStatus: string | null;
  invitationStatus: string;
  invitationCreatedAt: string;
  invitationExpiresAt: string;
  registrationLink: string;
}

export function getPlayers(): Promise<PlayerResponse[]> {
  return apiGet<PlayerResponse[]>("/api/players");
}

export function getGlobalPlayers(): Promise<PlayerResponse[]> {
  return apiGet<PlayerResponse[]>("/api/players/global");
}

export function getLocalPlayers(): Promise<PlayerResponse[]> {
  return apiGet<PlayerResponse[]>("/api/players/local");
}

export function getPlayer(playerId: number): Promise<PlayerResponse> {
  return apiGet<PlayerResponse>(`/api/players/${playerId}`);
}

export function createPlayer(
  request: CreatePlayerRequest,
): Promise<PlayerResponse> {
  return apiPost<PlayerResponse>("/api/players", request);
}

export function updatePlayer(
  playerId: number,
  request: CreatePlayerRequest,
): Promise<PlayerResponse> {
  return apiPut<PlayerResponse>(
    `/api/players/${playerId}`,
    request,
  );
}

export function deactivatePlayer(
  playerId: number,
): Promise<PlayerResponse> {
  return apiDelete<PlayerResponse>(
    `/api/players/${playerId}`,
  );
}

export function activatePlayer(
  playerId: number,
): Promise<PlayerResponse> {
  return apiPut<PlayerResponse>(
    `/api/players/${playerId}/activate`,
    {},
  );
}

export function validatePlayerExcel(
  file: File,
): Promise<PlayerImportResponse> {
  const formData = new FormData();
  formData.append("file", file);

  return apiPostMultipart<PlayerImportResponse>(
    "/api/players/import/validate",
    formData,
  );
}

export function importPlayersExcel(
  file: File,
): Promise<PlayerImportResponse> {
  const formData = new FormData();
  formData.append("file", file);

  return apiPostMultipart<PlayerImportResponse>(
    "/api/players/import",
    formData,
  );
}

export function invitePlayerRegistration(
  playerId: number,
): Promise<PlayerRegistrationRegenerateResponse> {
  return apiPost<PlayerRegistrationRegenerateResponse>(
    `/api/players/registrations/${playerId}/invite`,
    {},
  );
}


export function uploadPlayerPhoto(playerId: number, file: File): Promise<void> {
  const formData = new FormData();
  formData.append("file", file);
  return apiPostMultipart<void>(`/api/players/${playerId}/photo`, formData);
}
