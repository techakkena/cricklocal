import { useEffect, useMemo, useRef, useState } from "react";
import type {
  DeliveryResponse,
  ShortRunAdjustmentResponse,
} from "../api/types";

type ReviewTheme = "auto" | "dark" | "light";

interface OverByOverReviewProps {
  deliveries: DeliveryResponse[];
  adjustments?: ShortRunAdjustmentResponse[];
  title?: string;
  theme?: ReviewTheme;
}

function getDeliveryDescription(delivery: DeliveryResponse): string {
  if (delivery.wicket) {
    const dismissed = delivery.dismissedPlayerName
      ? delivery.dismissedPlayerName + " dismissed"
      : "Wicket";
    const dismissal = delivery.wicketType
      ? delivery.wicketType.replace(/_/g, " ")
      : "WICKET";
    const fielder = delivery.fielderName
      ? " · Fielder: " + delivery.fielderName
      : "";
    return dismissed + " · " + dismissal + fielder;
  }

  if (delivery.extraType && delivery.extraType !== "NONE") {
    return (
      delivery.extraType.replace(/_/g, " ") +
      " · " +
      delivery.extraRuns +
      " extra run(s)"
    );
  }

  if ((delivery.runsOffBat ?? 0) === 0) return "Dot ball";
  if (delivery.runsOffBat === 4) return "Four";
  if (delivery.runsOffBat === 6) return "Six";
  return delivery.runsOffBat + " run(s) off the bat";
}

function getOutcomeClasses(
  delivery: DeliveryResponse,
  theme: ReviewTheme,
): string {
  const isDark = theme === "dark";
  const isAuto = theme === "auto";

  if (delivery.wicket) {
    if (isDark) return "border-red-500/40 bg-red-500/10 text-red-300";
    if (isAuto) {
      return "border-red-200 bg-red-50 text-red-700 dark:border-red-500/40 dark:bg-red-500/10 dark:text-red-300";
    }
    return "border-red-200 bg-red-50 text-red-700";
  }

  if (delivery.extraType === "WIDE" || delivery.extraType === "NO_BALL") {
    if (isDark) return "border-amber-500/40 bg-amber-500/10 text-amber-300";
    if (isAuto) {
      return "border-amber-200 bg-amber-50 text-amber-700 dark:border-amber-500/40 dark:bg-amber-500/10 dark:text-amber-300";
    }
    return "border-amber-200 bg-amber-50 text-amber-700";
  }

  if (delivery.runsOffBat === 4 || delivery.runsOffBat === 6) {
    if (isDark) return "border-emerald-500/40 bg-emerald-500/10 text-emerald-300";
    if (isAuto) {
      return "border-emerald-200 bg-emerald-50 text-emerald-700 dark:border-emerald-500/40 dark:bg-emerald-500/10 dark:text-emerald-300";
    }
    return "border-emerald-200 bg-emerald-50 text-emerald-700";
  }

  if (isDark) return "border-gray-700 bg-gray-800 text-gray-200";
  if (isAuto) {
    return "border-gray-200 bg-gray-50 text-gray-700 dark:border-gray-700 dark:bg-gray-800 dark:text-gray-200";
  }
  return "border-gray-200 bg-gray-50 text-gray-700";
}

export default function OverByOverReview({
  deliveries,
  adjustments = [],
  title = "Over-by-Over Review",
  theme = "auto",
}: OverByOverReviewProps) {
  const manuallySelectedRef = useRef(false);
  const [isExpanded, setIsExpanded] = useState(true);
  const [selectedOverNumber, setSelectedOverNumber] = useState<number | null>(
    null,
  );

  const overGroups = useMemo(() => {
    const grouped = new Map<number, DeliveryResponse[]>();

    for (const delivery of deliveries) {
      if (delivery.overNumber == null) continue;
      const existing = grouped.get(delivery.overNumber) ?? [];
      existing.push(delivery);
      grouped.set(delivery.overNumber, existing);
    }

    return Array.from(grouped.entries())
      .map(([overNumber, overDeliveries]) => {
        const orderedDeliveries = [...overDeliveries].sort(
          (a, b) => a.deliveryNumber - b.deliveryNumber || a.id - b.id,
        );
        return {
          overNumber,
          deliveries: orderedDeliveries,
          runs: orderedDeliveries.reduce(
            (total, delivery) => total + (delivery.totalRuns ?? 0),
            0,
          ),
          wickets: orderedDeliveries.filter(
            (delivery) =>
              Boolean(delivery.wicket) &&
              delivery.wicketType !== "RETIRED_HURT",
          ).length,
          legalBalls: orderedDeliveries.filter(
            (delivery) => delivery.legalDelivery,
          ).length,
          bowlers: Array.from(
            new Set(orderedDeliveries.map((delivery) => delivery.bowlerName)),
          ).filter(Boolean),
        };
      })
      .sort((a, b) => a.overNumber - b.overNumber);
  }, [deliveries]);

  const latestOverNumber =
    overGroups.length > 0
      ? overGroups[overGroups.length - 1].overNumber
      : null;

  useEffect(() => {
    if (latestOverNumber === null) {
      setSelectedOverNumber(null);
      return;
    }

    const selectedStillExists = overGroups.some(
      (group) => group.overNumber === selectedOverNumber,
    );

    if (!manuallySelectedRef.current || !selectedStillExists) {
      if (!selectedStillExists) manuallySelectedRef.current = false;
      setSelectedOverNumber(latestOverNumber);
    }
  }, [latestOverNumber, overGroups, selectedOverNumber]);

  const selectedIndex = overGroups.findIndex(
    (group) => group.overNumber === selectedOverNumber,
  );
  const selectedOver =
    selectedIndex >= 0 ? overGroups[selectedIndex] : null;

  const selectOver = (overNumber: number) => {
    manuallySelectedRef.current = true;
    setSelectedOverNumber(overNumber);
  };

  const selectLatestOver = () => {
    manuallySelectedRef.current = false;
    setSelectedOverNumber(latestOverNumber);
  };

  const overAdjustments = selectedOver
    ? adjustments.filter(
        (adjustment) => adjustment.overNumber === selectedOver.overNumber,
      )
    : [];
  const activeDeduction = overAdjustments
    .filter((adjustment) => !adjustment.reversed)
    .reduce((total, adjustment) => total + adjustment.runsDeducted, 0);

  const styles =
    theme === "dark"
      ? {
          shell: "border-gray-800 bg-gray-900/70 text-gray-100",
          muted: "text-gray-400",
          control:
            "border-gray-700 bg-gray-950 text-gray-100 hover:bg-gray-800",
          summary: "border-gray-800 bg-gray-950/60",
          summaryLabel: "text-gray-400",
          summaryValue: "text-gray-100",
          delivery: "border-gray-800 bg-gray-950/50",
          deliveryMeta: "text-gray-400",
          deliveryText: "text-gray-100",
          neutralPill: "border-gray-700 bg-gray-800 text-gray-200",
          empty: "border-gray-700 text-gray-400",
        }
      : theme === "light"
        ? {
            shell: "border-gray-200 bg-white text-gray-900",
            muted: "text-gray-500",
            control:
              "border-gray-300 bg-white text-gray-800 hover:bg-gray-50",
            summary: "border-gray-200 bg-gray-50",
            summaryLabel: "text-gray-500",
            summaryValue: "text-gray-900",
            delivery: "border-gray-200 bg-white",
            deliveryMeta: "text-gray-500",
            deliveryText: "text-gray-900",
            neutralPill: "border-gray-200 bg-gray-50 text-gray-700",
            empty: "border-gray-300 text-gray-500",
          }
        : {
            shell:
              "border-gray-200 bg-white text-gray-900 dark:border-gray-800 dark:bg-gray-900/70 dark:text-gray-100",
            muted: "text-gray-500 dark:text-gray-400",
            control:
              "border-gray-300 bg-white text-gray-800 hover:bg-gray-50 dark:border-gray-700 dark:bg-gray-950 dark:text-gray-100 dark:hover:bg-gray-800",
            summary:
              "border-gray-200 bg-gray-50 dark:border-gray-800 dark:bg-gray-950/60",
            summaryLabel: "text-gray-500 dark:text-gray-400",
            summaryValue: "text-gray-900 dark:text-gray-100",
            delivery:
              "border-gray-200 bg-white dark:border-gray-800 dark:bg-gray-950/50",
            deliveryMeta: "text-gray-500 dark:text-gray-400",
            deliveryText: "text-gray-900 dark:text-gray-100",
            neutralPill:
              "border-gray-200 bg-gray-50 text-gray-700 dark:border-gray-700 dark:bg-gray-800 dark:text-gray-200",
            empty: "border-gray-300 text-gray-500 dark:border-gray-700 dark:text-gray-400",
          };

  return (
    <section className={"rounded-2xl border p-4 sm:p-5 " + styles.shell}>
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="min-w-0">
          <h3 className="text-base font-bold">{title}</h3>
          <p className={"mt-1 text-xs " + styles.muted}>
            {isExpanded
              ? "Select an over to review each ball, runs and score progression."
              : "Over review is collapsed. Open it to view ball-by-ball details."}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <span className="rounded-full bg-brand-500/10 px-3 py-1 text-xs font-semibold text-brand-600 dark:text-brand-400">
            {overGroups.length} over(s)
          </span>
          <button
            type="button"
            aria-expanded={isExpanded}
            onClick={() => setIsExpanded((current) => !current)}
            className={
              "h-9 rounded-lg border px-3 text-xs font-semibold " +
              styles.control
            }
          >
            {isExpanded ? "Close review ▲" : "Open review ▼"}
          </button>
        </div>
      </div>

      {isExpanded && (
        <>
          {overGroups.length > 0 && (
            <div className="mt-4 flex flex-wrap items-center justify-end gap-2">
              <button
                type="button"
                aria-label="Previous over"
                disabled={selectedIndex <= 0}
                onClick={() =>
                  selectedIndex > 0 &&
                  selectOver(overGroups[selectedIndex - 1].overNumber)
                }
                className={
                  "h-9 w-9 rounded-lg border text-lg font-semibold disabled:cursor-not-allowed disabled:opacity-40 " +
                  styles.control
                }
              >
                ‹
              </button>
              <select
                aria-label="Select over"
                value={selectedOverNumber ?? ""}
                onChange={(event) => selectOver(Number(event.target.value))}
                className={
                  "h-9 min-w-[150px] rounded-lg border px-3 text-sm font-semibold outline-none " +
                  styles.control
                }
              >
                {overGroups.map((group) => (
                  <option key={group.overNumber} value={group.overNumber}>
                    {"Over " +
                      group.overNumber +
                      " · " +
                      group.runs +
                      " runs · " +
                      group.legalBalls +
                      " balls"}
                  </option>
                ))}
              </select>
              <button
                type="button"
                aria-label="Next over"
                disabled={
                  selectedIndex < 0 || selectedIndex >= overGroups.length - 1
                }
                onClick={() =>
                  selectedIndex >= 0 &&
                  selectedIndex < overGroups.length - 1 &&
                  selectOver(overGroups[selectedIndex + 1].overNumber)
                }
                className={
                  "h-9 w-9 rounded-lg border text-lg font-semibold disabled:cursor-not-allowed disabled:opacity-40 " +
                  styles.control
                }
              >
                ›
              </button>
              <button
                type="button"
                onClick={selectLatestOver}
                disabled={selectedOverNumber === latestOverNumber}
                className={
                  "h-9 rounded-lg border px-3 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-40 " +
                  styles.control
                }
              >
                Latest
              </button>
            </div>
          )}
      {!selectedOver ? (
        <p className={"mt-4 rounded-xl border border-dashed p-5 text-center text-sm " + styles.empty}>
          No deliveries recorded for this innings yet.
        </p>
      ) : (
        <>
          <div className="mt-4 flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="text-sm font-bold">
                Over {selectedOver.overNumber}
              </p>
              <p className={"mt-0.5 text-xs " + styles.muted}>
                {selectedOver.bowlers.length > 0
                  ? "Bowler: " + selectedOver.bowlers.join(", ")
                  : "Bowler not available"}
              </p>
            </div>
            {activeDeduction > 0 && (
              <span className="rounded-lg bg-amber-500/10 px-2.5 py-1 text-xs font-semibold text-amber-600 dark:text-amber-300">
                −{activeDeduction} short-run deduction
              </span>
            )}
          </div>

          <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
            {[
              ["Runs", selectedOver.runs],
              ["Legal balls", selectedOver.legalBalls],
              ["Wickets", selectedOver.wickets],
              ["Deliveries", selectedOver.deliveries.length],
            ].map(([label, value]) => (
              <div
                key={label}
                className={"rounded-lg border px-3 py-2 " + styles.summary}
              >
                <p className={"text-[10px] font-semibold uppercase tracking-wide " + styles.summaryLabel}>
                  {label}
                </p>
                <p className={"mt-0.5 text-sm font-bold " + styles.summaryValue}>
                  {value}
                </p>
              </div>
            ))}
          </div>

          <div className="mt-4">
            <p className={"mb-2 text-xs font-semibold uppercase tracking-wide " + styles.muted}>
              Ball sequence
            </p>
            <div className="flex flex-wrap gap-1.5">
              {selectedOver.deliveries.map((delivery) => (
                <span
                  key={delivery.id}
                  title={getDeliveryDescription(delivery)}
                  className={
                    "inline-flex min-h-8 items-center justify-center rounded-full border px-2.5 text-xs font-bold " +
                    getOutcomeClasses(delivery, theme)
                  }
                >
                  {selectedOver.overNumber + "." + delivery.ballInOver}
                </span>
              ))}
            </div>
          </div>

          <div className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2 xl:grid-cols-3">
            {selectedOver.deliveries.map((delivery) => (
              <article
                key={delivery.id}
                className={"min-w-0 rounded-xl border p-3 " + styles.delivery}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <span
                      className={
                        "inline-flex rounded-md border px-2 py-0.5 text-xs font-bold " +
                        getOutcomeClasses(delivery, theme)
                      }
                    >
                      {selectedOver.overNumber + "." + delivery.ballInOver}
                    </span>
                    <p className={"mt-1 truncate text-xs " + styles.deliveryMeta}>
                      {delivery.batterName} · {delivery.bowlerName}
                    </p>
                  </div>
                  <div className="shrink-0 text-right">
                    <p className={"text-sm font-bold " + styles.deliveryText}>
                      {delivery.totalRuns} run(s)
                    </p>
                    <p className={"mt-0.5 text-[11px] " + styles.deliveryMeta}>
                      {delivery.inningsTotalRuns}/{delivery.inningsWickets}
                    </p>
                  </div>
                </div>

                <div className={"mt-2 flex flex-wrap gap-x-3 gap-y-1 text-[11px] " + styles.deliveryMeta}>
                  <span>Bat: {delivery.runsOffBat}</span>
                  <span>Extras: {delivery.extraRuns}</span>
                  {delivery.extraType !== "NONE" && (
                    <span>{delivery.extraType.replace(/_/g, " ")}</span>
                  )}
                </div>
                <p className={"mt-1 text-xs " + styles.deliveryMeta}>
                  {getDeliveryDescription(delivery)}
                </p>
              </article>
            ))}
          </div>

          {overAdjustments.length > 0 && (
            <div className="mt-3 rounded-lg border border-amber-300/50 bg-amber-50/60 p-3 dark:border-amber-900/50 dark:bg-amber-950/20">
              <p className="mb-2 text-xs font-bold uppercase tracking-wide text-amber-700 dark:text-amber-300">
                Short-run adjustments
              </p>
              <div className="space-y-1.5">
                {overAdjustments.map((adjustment) => (
                  <div
                    key={adjustment.id}
                    className="flex flex-wrap items-center justify-between gap-2 text-xs"
                  >
                    <span className="text-gray-700 dark:text-gray-300">
                      {adjustment.reason || "Short-run deduction"} · −
                      {adjustment.runsDeducted} run(s)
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
        </>
      )}
        </>
      )}
    </section>
  );
}
