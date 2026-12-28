import { apiDelete, apiGet, apiPost, apiPut } from "./apiClient";
import type {
  AddPlayerToMatchRequest,
  ReplaceMatchPlayerRequest,
  InningsResponse,
  MatchLineupResponse,
  MatchResponse,
  PlayingXIResponse,
  ScorecardResponse,
  StartInningsRequest,
  InningsStateResponse,
  SetInningsStateRequest,
  RecordDeliveryRequest,
  DeliveryResponse,
} from "./types";

export interface CreateMatchRequest {
  name: string;
  format: string;
  totalOvers: number;
  maxPlayersPerTeam: number;
  scheduledAt: string;
  venue?: string;
  teamAId: number;
  seriesId?: number;
  matchNumber?: number;
  teamBId: number;
}

export interface GenerateScoreOperatorAccessResponse {
  matchId: number;
  accessToken: string;
  securityCode: string;
  expiresAt: string;
}

export interface ValidateScoreOperatorAccessRequest {
  accessToken: string;
  securityCode: string;
}

export interface ValidateScoreOperatorAccessResponse {
  matchId: number;
  sessionToken: string;
  expiresAt: string;
}

export interface GenerateScoreDisplayAccessResponse {
  matchId: number;
  displayToken: string;
  expiresAt: string;
}

export interface ValidateScoreDisplayAccessResponse {
  matchId: number;
  expiresAt: string;
}

function displayTokenHeaders(
  displayToken?: string,
): Record<string, string> {
  return displayToken
    ? { "X-Public-Display-Token": displayToken }
    : {};
}

function scoreOperatorSessionHeaders(): Record<string, string> {
  const sessionToken = sessionStorage.getItem(
    "cricklocal_score_operator_session",
  );
  return sessionToken
    ? { "X-Score-Operator-Session": sessionToken }
    : {};
}

function scoreAccessHeaders(displayToken?: string): Record<string, string> {
  return {
    ...displayTokenHeaders(displayToken),
    ...scoreOperatorSessionHeaders(),
  };
}

export function validateScoreOperatorAccess(
  request: ValidateScoreOperatorAccessRequest,
): Promise<ValidateScoreOperatorAccessResponse> {
  return apiPost<ValidateScoreOperatorAccessResponse>(
    "/api/matches/score-operator/access/validate",
    request,
  );
}

export function getMatches(): Promise<MatchResponse[]> {
  return apiGet<MatchResponse[]>("/api/matches");
}

export function getMatchHistory(): Promise<MatchResponse[]> {
  return apiGet<MatchResponse[]>("/api/matches/history");
}

export function getMatchById(
  matchId: number,
  displayToken?: string,
): Promise<MatchResponse> {
  return apiGet<MatchResponse>(
    `/api/matches/${matchId}`,
    scoreAccessHeaders(displayToken),
  );
}

export function createMatch(
  request: CreateMatchRequest,
): Promise<MatchResponse> {
  return apiPost<MatchResponse>("/api/matches", request);
}

export function updateMatch(
  matchId: number,
  request: CreateMatchRequest,
): Promise<MatchResponse> {
  return apiPut<MatchResponse>(
    `/api/matches/${matchId}`,
    request,
  );
}

export function deleteMatch(matchId: number): Promise<void> {
  return apiDelete<void>(`/api/matches/${matchId}`);
}

export function abandonMatch(
    matchId: number,
    reason: string,
  ): Promise<MatchResponse> {
    return apiPost<MatchResponse>(
      `/api/matches/${matchId}/abandon`,
      { reason },
    );
}

export function generateScoreOperatorAccess(
  matchId: number,
): Promise<GenerateScoreOperatorAccessResponse> {
  return apiPost<GenerateScoreOperatorAccessResponse>(
    `/api/matches/${matchId}/score-operator/access`,
    {},
  );
}

export function generateScoreDisplayAccess(
  matchId: number,
): Promise<GenerateScoreDisplayAccessResponse> {
  return apiPost<GenerateScoreDisplayAccessResponse>(
    `/api/matches/${matchId}/score-display/access`,
    {},
  );
}

export function validateScoreDisplayAccess(
  displayToken: string,
): Promise<ValidateScoreDisplayAccessResponse> {
  return apiGet<ValidateScoreDisplayAccessResponse>(
    `/api/matches/score-display/access/${displayToken}`,
  );
}

export function revokeScoreDisplayAccess(
  matchId: number,
): Promise<void> {
  return apiDelete<void>(
    `/api/matches/${matchId}/score-display/access`,
  );
}

export function revokeScoreOperatorAccess(
  matchId: number,
): Promise<void> {
  return apiDelete<void>(
    `/api/matches/${matchId}/score-operator/access`,
  );
}

export function startMatchInnings(
    matchId: number,
    request: StartInningsRequest,
  ): Promise<InningsResponse> {
    return apiPost<InningsResponse>(
      `/api/matches/${matchId}/innings`,
      request,
      scoreOperatorSessionHeaders(),
    );
}

export function setInningsState(
  inningsId: number,
  request: SetInningsStateRequest,
): Promise<InningsStateResponse> {
  return apiPost<InningsStateResponse>(
    `/api/innings/${inningsId}/state`,
    request,
  );
}

export function getInningsState(
  inningsId: number,
  displayToken?: string,
): Promise<InningsStateResponse> {
  return apiGet<InningsStateResponse>(
    `/api/innings/${inningsId}/state`,
    scoreAccessHeaders(displayToken),
  );
}

export function recordDelivery(
  inningsId: number,
  request: RecordDeliveryRequest,
): Promise<DeliveryResponse> {
  return apiPost<DeliveryResponse>(
    `/api/innings/${inningsId}/deliveries`,
    request,
  );
}

export function getInningsDeliveries(
  inningsId: number,
  displayToken?: string,
): Promise<DeliveryResponse[]> {
  return apiGet<DeliveryResponse[]>(
    `/api/innings/${inningsId}/deliveries`,
    scoreAccessHeaders(displayToken),
  );
}

export function undoLastDelivery(
  inningsId: number,
): Promise<void> {
  return apiPost<void>(
    `/api/innings/${inningsId}/deliveries/undo`,
    {},
  );
}

export function getMatchInnings(matchId: number): Promise<InningsResponse[]> {
  return apiGet<InningsResponse[]>(
    `/api/matches/${matchId}/innings`,
    scoreOperatorSessionHeaders(),
  );
}


export function getMatchScorecard(
  matchId: number,
  displayToken?: string,
): Promise<ScorecardResponse> {
  return apiGet<ScorecardResponse>(
    `/api/matches/${matchId}/scorecard`,
    scoreAccessHeaders(displayToken),
  );
}

export function getMatchLineup(
  matchId: number,
  displayToken?: string,
): Promise<MatchLineupResponse[]> {
  return apiGet<MatchLineupResponse[]>(
    `/api/matches/${matchId}/lineup`,
    scoreAccessHeaders(displayToken),
  );
}

export function getTeamMatchLineup(
  matchId: number,
  teamId: number,
): Promise<MatchLineupResponse[]> {
  return apiGet<MatchLineupResponse[]>(
    `/api/matches/${matchId}/lineup/team/${teamId}`,
  );
}

export function getFinalizedPlayingXI(
  matchId: number,
  teamId: number,
): Promise<PlayingXIResponse> {
  return apiGet<PlayingXIResponse>(
    `/api/matches/${matchId}/lineup/team/${teamId}/finalized`,
  );
}

export function addPlayerToMatch(
  matchId: number,
  request: AddPlayerToMatchRequest,
): Promise<MatchLineupResponse> {
  return apiPost<MatchLineupResponse>(
    `/api/matches/${matchId}/lineup`,
    request,
  );
}

export function replaceMatchPlayer(
  matchId: number,
  teamId: number,
  request: ReplaceMatchPlayerRequest,
): Promise<MatchLineupResponse> {
  return apiPost<MatchLineupResponse>(
    `/api/matches/${matchId}/lineup/team/${teamId}/replace`,
    request,
  );
}

export function finalizePlayingXI(
  matchId: number,
  teamId: number,
): Promise<PlayingXIResponse> {
  return apiPost<PlayingXIResponse>(
    `/api/matches/${matchId}/lineup/team/${teamId}/finalize`,
    {},
  );
}