import { useEffect, useMemo, useRef, useState } from "react";
import type {
  DeliveryResponse,
  ShortRunAdjustmentResponse,
} from "../api/types";

interface OverByOverReviewProps {
  deliveries: DeliveryResponse[];
  adjustments?: ShortRunAdjustmentResponse[];
  title?: string;
}

function getDeliveryLabel(delivery: DeliveryResponse): string {
  if (delivery.wicket) return "W";

  switch (delivery.extraType) {
    case "WIDE": {
      const additionalRuns = Math.max(
        0,
        (delivery.extraRuns ?? 0) - 1,
      );
      return additionalRuns > 0 ? `Wd+${additionalRuns}` : "Wd";
    }
    case "NO_BALL":
      return (delivery.runsOffBat ?? 0) > 0
        ? `Nb+${delivery.runsOffBat}`
        : "Nb";
    case "BYE":
      return `B${delivery.extraRuns ?? delivery.totalRuns}`;
    case "LEG_BYE":
      return `Lb${delivery.extraRuns ?? delivery.totalRuns}`;
    case "PENALTY":
      return `P${delivery.extraRuns ?? delivery.totalRuns}`;
    default:
      return String(delivery.totalRuns ?? 0);
  }
}

function getDeliveryDescription(delivery: DeliveryResponse): string {
  if (delivery.wicket) {
    const dismissed = delivery.dismissedPlayerName
      ? `${delivery.dismissedPlayerName} dismissed`
      : "Wicket";
    const dismissal = delivery.wicketType
      ? delivery.wicketType.replace(/_/g, " ")
      : "WICKET";
    const fielder = delivery.fielderName
      ? ` · Fielder: ${delivery.fielderName}`
      : "";
    return `${dismissed} · ${dismissal}${fielder}`;
  }

  if (delivery.extraType && delivery.extraType !== "NONE") {
    return `${delivery.extraType.replace(/_/g, " ")} · ${delivery.extraRuns} extra run(s)`;
  }

  if ((delivery.runsOffBat ?? 0) === 0) return "Dot ball";
  if (delivery.runsOffBat === 4) return "Four";
  if (delivery.runsOffBat === 6) return "Six";
  return `${delivery.runsOffBat} run(s) off the bat`;
}

function getOutcomeClasses(delivery: DeliveryResponse): string {
  if (delivery.wicket) {
    return "border-red-500/40 bg-red-500/10 text-red-500";
  }

  if (delivery.extraType === "WIDE" || delivery.extraType === "NO_BALL") {
    return "border-amber-500/40 bg-amber-500/10 text-amber-500";
  }

  if (delivery.runsOffBat === 4 || delivery.runsOffBat === 6) {
    return "border-emerald-500/40 bg-emerald-500/10 text-emerald-500";
  }

  return "border-gray-300 bg-gray-100 text-gray-800 dark:border-gray-700 dark:bg-gray-800 dark:text-gray-100";
}

export default function OverByOverReview({
  deliveries,
  adjustments = [],
  title = "Over-by-Over Review",
}: OverByOverReviewProps) {
  const manuallySelectedRef = useRef(false);
  const [expandedOver, setExpandedOver] = useState<number | null>(null);

  const overGroups = useMemo(() => {
    const grouped = new Map<number, DeliveryResponse[]>();

    for (const delivery of deliveries) {
      const overNumber = delivery.overNumber;
      if (overNumber == null) continue;

      const existing = grouped.get(overNumber) ?? [];
      existing.push(delivery);
      grouped.set(overNumber, existing);
    }

    return Array.from(grouped.entries())
      .map(([overNumber, overDeliveries]) => ({
        overNumber,
        deliveries: [...overDeliveries].sort(
          (a, b) =>
            a.deliveryNumber - b.deliveryNumber ||
            a.id - b.id,
        ),
      }))
      .sort((a, b) => a.overNumber - b.overNumber);
  }, [deliveries]);

  const latestOverNumber =
    overGroups.length > 0
      ? overGroups[overGroups.length - 1].overNumber
      : null;

  useEffect(() => {
    if (!manuallySelectedRef.current && latestOverNumber !== null) {
      setExpandedOver(latestOverNumber);
    }
  }, [latestOverNumber]);

  const toggleOver = (overNumber: number) => {
    manuallySelectedRef.current = true;
    setExpandedOver((current) =>
      current === overNumber ? null : overNumber,
    );
  };

  return (
    <section className="rounded-2xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03] sm:p-6">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-lg font-bold text-gray-900 dark:text-white">
            {title}
          </h3>
          <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
            Review every delivery, extra, wicket and over total.
          </p>
        </div>
        <span className="rounded-full bg-brand-500/10 px-3 py-1 text-xs font-semibold text-brand-600 dark:text-brand-400">
          {overGroups.length} over(s)
        </span>
      </div>

      {overGroups.length === 0 ? (
        <p className="rounded-xl border border-dashed border-gray-300 p-5 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
          No deliveries recorded for this innings yet.
        </p>
      ) : (
        <div className="space-y-3">
          {overGroups.map(({ overNumber, deliveries: overDeliveries }) => {
            const overAdjustments = adjustments.filter(
              (adjustment) => adjustment.overNumber === overNumber,
            );
            const activeDeduction = overAdjustments
              .filter((adjustment) => !adjustment.reversed)
              .reduce(
                (total, adjustment) => total + adjustment.runsDeducted,
                0,
              );
            const ballRuns = overDeliveries.reduce(
              (total, delivery) => total + (delivery.totalRuns ?? 0),
              0,
            );
            const wickets = overDeliveries.filter(
              (delivery) =>
                Boolean(delivery.wicket) &&
                delivery.wicketType !== "RETIRED_HURT",
            ).length;
            const legalBalls = overDeliveries.filter(
              (delivery) => delivery.legalDelivery,
            ).length;
            const bowlers = Array.from(
              new Set(overDeliveries.map((delivery) => delivery.bowlerName)),
            ).filter(Boolean);
            const expanded = expandedOver === overNumber;

            return (
              <div
                key={overNumber}
                className="overflow-hidden rounded-xl border border-gray-200 dark:border-gray-800"
              >
                <button
                  type="button"
                  onClick={() => toggleOver(overNumber)}
                  aria-expanded={expanded}
                  className="flex w-full flex-col gap-3 bg-gray-50 px-4 py-3 text-left transition hover:bg-gray-100 dark:bg-gray-900/60 dark:hover:bg-gray-900 sm:flex-row sm:items-center sm:justify-between"
                >
                  <div className="flex min-w-0 items-center gap-3">
                    <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-500/10 text-sm font-black text-brand-600 dark:text-brand-400">
                      {overNumber}
                    </span>
                    <div className="min-w-0">
                      <p className="font-semibold text-gray-900 dark:text-white">
                        Over {overNumber}
                      </p>
                      <p className="truncate text-xs text-gray-500 dark:text-gray-400">
                        {bowlers.length > 0
                          ? `Bowler: ${bowlers.join(", ")}`
                          : "Bowler not available"}
                        {" · "}
                        {legalBalls} legal ball(s)
                      </p>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2 sm:justify-end">
                    <span className="rounded-lg bg-white px-3 py-1.5 text-sm font-bold text-gray-900 dark:bg-gray-800 dark:text-white">
                      {ballRuns} run(s)
                    </span>
                    {wickets > 0 && (
                      <span className="rounded-lg bg-red-500/10 px-3 py-1.5 text-sm font-bold text-red-500">
                        {wickets} wicket(s)
                      </span>
                    )}
                    {activeDeduction > 0 && (
                      <span className="rounded-lg bg-amber-500/10 px-3 py-1.5 text-sm font-bold text-amber-600 dark:text-amber-400">
                        −{activeDeduction} short
                      </span>
                    )}
                    <span className="px-1 text-sm text-gray-500 dark:text-gray-400">
                      {expanded ? "▲" : "▼"}
                    </span>
                  </div>
                </button>

                {expanded && (
                  <div className="space-y-4 border-t border-gray-200 p-3 dark:border-gray-800 sm:p-4">
                    <div className="flex flex-wrap gap-2">
                      {overDeliveries.map((delivery) => (
                        <div
                          key={delivery.id}
                          title={getDeliveryDescription(delivery)}
                          className={`flex min-h-11 min-w-11 items-center justify-center rounded-full border px-3 text-xs font-black ${getOutcomeClasses(delivery)}`}
                        >
                          {delivery.ballInOver != null
                            ? `${overNumber}.${delivery.ballInOver} `
                            : ""}
                          {getDeliveryLabel(delivery)}
                        </div>
                      ))}
                    </div>

                    <div className="overflow-x-auto rounded-lg border border-gray-200 dark:border-gray-800">
                      <table className="w-full min-w-[720px] text-left text-sm">
                        <thead className="bg-gray-50 text-xs uppercase text-gray-500 dark:bg-gray-900 dark:text-gray-400">
                          <tr>
                            <th className="px-3 py-2">Ball</th>
                            <th className="px-3 py-2">Batter</th>
                            <th className="px-3 py-2">Bowler</th>
                            <th className="px-3 py-2 text-right">Bat</th>
                            <th className="px-3 py-2 text-right">Extras</th>
                            <th className="px-3 py-2 text-right">Total</th>
                            <th className="px-3 py-2 text-right">Score</th>
                            <th className="px-3 py-2">Event</th>
                          </tr>
                        </thead>
                        <tbody>
                          {overDeliveries.map((delivery) => (
                            <tr
                              key={delivery.id}
                              className="border-t border-gray-100 dark:border-gray-800"
                            >
                              <td className="whitespace-nowrap px-3 py-3 font-semibold">
                                {overNumber}.{delivery.ballInOver}
                                {!delivery.legalDelivery && (
                                  <span className="ml-1 text-[10px] text-amber-600 dark:text-amber-400">
                                    EXTRA
                                  </span>
                                )}
                              </td>
                              <td className="whitespace-nowrap px-3 py-3">
                                {delivery.batterName}
                              </td>
                              <td className="whitespace-nowrap px-3 py-3">
                                {delivery.bowlerName}
                              </td>
                              <td className="px-3 py-3 text-right">
                                {delivery.runsOffBat}
                              </td>
                              <td className="px-3 py-3 text-right">
                                {delivery.extraRuns}
                                {delivery.extraType !== "NONE" && (
                                  <span className="ml-1 text-xs text-gray-500">
                                    {delivery.extraType.replace(/_/g, " ")}
                                  </span>
                                )}
                              </td>
                              <td className="px-3 py-3 text-right font-bold">
                                {delivery.totalRuns}
                              </td>
                              <td className="whitespace-nowrap px-3 py-3 text-right font-semibold">
                                {delivery.inningsTotalRuns}/{delivery.inningsWickets}
                              </td>
                              <td className="min-w-[180px] px-3 py-3">
                                {getDeliveryDescription(delivery)}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>

                    {overAdjustments.length > 0 && (
                      <div className="rounded-lg border border-amber-300/50 bg-amber-50/60 p-3 dark:border-amber-900/50 dark:bg-amber-950/20">
                        <p className="mb-2 text-xs font-bold uppercase tracking-wide text-amber-700 dark:text-amber-300">
                          Short-run adjustments for this over
                        </p>
                        <div className="space-y-2">
                          {overAdjustments.map((adjustment) => (
                            <div
                              key={adjustment.id}
                              className="flex flex-wrap items-center justify-between gap-2 text-sm"
                            >
                              <span className="text-gray-700 dark:text-gray-300">
                                {adjustment.reason || "Short-run deduction"}
                                {" · "}
                                −{adjustment.runsDeducted} run(s)
                              </span>
                              <span
                                className={
                                  adjustment.reversed
                                    ? "text-gray-500"
                                    : "font-semibold text-amber-700 dark:text-amber-300"
                                }
                              >
                                {adjustment.reversed ? "REVERSED" : "ACTIVE"}
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}
