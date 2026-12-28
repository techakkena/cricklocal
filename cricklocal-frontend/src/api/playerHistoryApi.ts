import { apiGet } from "./apiClient";
import type { PlayerMatchHistoryResponse } from "./types";

export function getPlayerMatchHistory(
  playerId: number,
): Promise<PlayerMatchHistoryResponse[]> {
  return apiGet<PlayerMatchHistoryResponse[]>(`/api/players/${playerId}/history`);
}
