import { apiGet, apiPut } from "./apiClient";

export interface AwardPointRule {
  id: number;
  ruleKey: string;
  displayName: string;
  pointsPerUnit: number;
  enabled: boolean;
  mandatory: boolean;
  sortOrder: number;
}

export interface AwardPointRuleUpdateRequest {
  ruleKey: string;
  pointsPerUnit: number;
  enabled: boolean;
}

export function getAwardPointRules(): Promise<AwardPointRule[]> {
  return apiGet<AwardPointRule[]>("/api/awards/points-rules");
}

export function updateAwardPointRules(
  requests: AwardPointRuleUpdateRequest[],
): Promise<AwardPointRule[]> {
  return apiPut<AwardPointRule[]>("/api/awards/points-rules", requests);
}