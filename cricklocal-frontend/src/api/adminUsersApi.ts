import { apiGet, apiPost } from "./apiClient";

export interface AdminPromotionCandidate {
  userId: number;
  displayName: string;
  email: string | null;
  role: "PLAYER" | "ADMIN";
  adminAccessExpiresAt: string | null;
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

export type AdminWithdrawalTarget = "PLAYER" | "VIEWER";

export async function getActiveAdmins(): Promise<AdminPromotionCandidate[]> {
  return apiGet<AdminPromotionCandidate[]>("/api/admin/users/admins");
}

export async function withdrawAdminRole(
  userId: number,
  targetRole: AdminWithdrawalTarget
): Promise<void> {
  await apiPost<unknown>(`/api/admin/users/${userId}/withdraw-admin`, {
    targetRole,
  });
}
