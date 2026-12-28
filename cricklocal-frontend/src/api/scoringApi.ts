import { apiGet, apiPost, apiPostNoContent } from "./apiClient";
import type {
  BattingInningsResponse,
  BowlingInningsResponse,
  DeliveryResponse,
  InningsStateResponse,
  RecordDeliveryRequest,
  RetireHurtRequest,
  SetInningsStateRequest,
} from "./types";

function getScoreOperatorSessionHeaders(): Record<string, string> {
  const sessionToken = sessionStorage.getItem(
    "cricklocal_score_operator_session",
  );

  return sessionToken
    ? {
        "X-Score-Operator-Session": sessionToken,
      }
    : {};
}

export function getInningsState(
  inningsId: number,
): Promise<InningsStateResponse> {
  return apiGet<InningsStateResponse>(
    `/api/innings/${inningsId}/state`,
    getScoreOperatorSessionHeaders(),
  );
}

export function setInningsState(
  inningsId: number,
  request: SetInningsStateRequest,
): Promise<InningsStateResponse> {
  return apiPost<InningsStateResponse>(
    `/api/innings/${inningsId}/state`,
    request,
    getScoreOperatorSessionHeaders(),
  );
}

export function getDeliveries(
  inningsId: number,
): Promise<DeliveryResponse[]> {
  return apiGet<DeliveryResponse[]>(
    `/api/innings/${inningsId}/deliveries`,
    getScoreOperatorSessionHeaders(),
  );
}

export function recordDelivery(
  inningsId: number,
  request: RecordDeliveryRequest,
): Promise<DeliveryResponse> {
  return apiPost<DeliveryResponse>(
    `/api/innings/${inningsId}/deliveries`,
    request,
    getScoreOperatorSessionHeaders(),
  );
}

export function retireHurt(
  inningsId: number,
  request: RetireHurtRequest,
): Promise<void> {
  return apiPostNoContent(
    `/api/innings/${inningsId}/retired-hurt`,
    request,
    getScoreOperatorSessionHeaders(),
  );
}

export function undoLastDelivery(
  inningsId: number,
): Promise<void> {
  return apiPostNoContent(
    `/api/innings/${inningsId}/deliveries/undo`,
    {},
    getScoreOperatorSessionHeaders(),
  );
}

export function getBattingInnings(
  inningsId: number,
): Promise<BattingInningsResponse[]> {
  return apiGet<BattingInningsResponse[]>(
    `/api/innings/${inningsId}/batting`,
    getScoreOperatorSessionHeaders(),
  );
}

export function getBowlingInnings(
  inningsId: number,
): Promise<BowlingInningsResponse[]> {
  return apiGet<BowlingInningsResponse[]>(
    `/api/innings/${inningsId}/bowling`,
    getScoreOperatorSessionHeaders(),
  );
}

export function completeMatch(
  matchId: number,
): Promise<unknown> {
  return apiPost<unknown>(
    `/api/matches/${matchId}/complete`,
    {},
    getScoreOperatorSessionHeaders(),
  );
}


export interface ShortRunAdjustmentRequest {
  runsDeducted: number;
  reason?: string;
}

export interface ShortRunAdjustmentResponse {
  id: number;
  inningsId: number;
  runsDeducted: number;
  reason: string | null;
  createdAt: string;
  updatedTotalRuns: number;
}

export function deductShortRuns(
  inningsId: number,
  request: ShortRunAdjustmentRequest,
): Promise<ShortRunAdjustmentResponse> {
  return apiPost<ShortRunAdjustmentResponse>(
    `/api/innings/${inningsId}/short-run-adjustments`,
    request,
    getScoreOperatorSessionHeaders(),
  );
}
