import { apiGet } from "./apiClient";
import type { PlayerPortalResponse } from "./types";

export function getMyCricket(): Promise<PlayerPortalResponse> {
  return apiGet<PlayerPortalResponse>("/api/player-portal/me");
}
