import { apiGet, apiPost } from "./apiClient";

export interface AdminPromotionCandidate {
  userId: number;
  displayName: string;
  email: string | null;
  role: "PLAYER";
}

export async function getEligiblePlayersForAdminPromotion(): Promise<
  AdminPromotionCandidate[]
> {
  return apiGet<AdminPromotionCandidate[]>(
    "/api/admin/users/eligible-players"
  );
}

export async function promotePlayerToAdmin(userId: number): Promise<void> {
  await apiPost<unknown>(
    `/api/admin/users/${userId}/approve-admin`,
    {}
  );
}
