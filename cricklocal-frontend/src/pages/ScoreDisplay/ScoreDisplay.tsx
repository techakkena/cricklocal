import { API_BASE_URL } from "../../api/apiClient";
import { useEffect, useRef, useState } from "react";
import { useParams } from "react-router";

import {
  getInningsDeliveries,
  getInningsState,
  getMatchById,
  getMatchLineup,
  getMatchScorecard,
  validateScoreDisplayAccess,
} from "../../api/matchesApi";

import OverByOverReview from "../../components/OverByOverReview";

import type {
  DeliveryResponse,
  InningsStateResponse,
  MatchLineupResponse,
  MatchResponse,
  ScorecardResponse,
} from "../../api/types";

function formatOvers(legalBalls: number): string {
  return `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`;
}

function formatAwardDate(value: string | null | undefined): string {
  if (!value) return "";

  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

function getCurrentInnings(scorecard: ScorecardResponse) {
  const activeInnings = [...scorecard.innings]
    .filter(
      (innings) =>
        innings.status === "LIVE" ||
        innings.status === "IN_PROGRESS",
    )
    .sort((a, b) => b.inningsNumber - a.inningsNumber);

  if (activeInnings.length > 0) return activeInnings[0];

  return [...scorecard.innings].sort(
    (a, b) => b.inningsNumber - a.inningsNumber,
  )[0] ?? null;
}

function getStatusLabel(scorecard: ScorecardResponse): string {
  const hasActiveInnings = scorecard.innings.some(
    (innings) =>
      innings.status === "LIVE" ||
      innings.status === "IN_PROGRESS",
  );

  if (hasActiveInnings) {
    return "LIVE";
  }

  const latestInnings =
    scorecard.innings[scorecard.innings.length - 1];

  if (latestInnings?.status === "COMPLETED") {
    return "INNINGS BREAK";
  }

  return "MATCH CENTRE";
}


function getDeliveryRuns(delivery: DeliveryResponse): number {
  const item = delivery as DeliveryResponse & {
    runsOffBat?: number;
    extraRuns?: number;
  };

  return (
    (item.runsOffBat ?? 0) +
    (item.extraRuns ?? 0)
  );
}

function getExtrasBreakdown(deliveries: DeliveryResponse[]) {
  const totals = {
    byes: 0,
    legByes: 0,
    wides: 0,
    noBalls: 0,
    penalty: 0,
    total: 0,
  };

  for (const delivery of deliveries) {
    const runs = delivery.extraRuns ?? 0;

    switch (delivery.extraType) {
      case "BYE":
        totals.byes += runs;
        break;
      case "LEG_BYE":
        totals.legByes += runs;
        break;
      case "WIDE":
        totals.wides += runs;
        break;
      case "NO_BALL":
        totals.noBalls += runs;
        break;
      case "PENALTY":
        totals.penalty += runs;
        break;
      default:
        break;
    }

    totals.total += runs;
  }

  return totals;
}

function getTopPerformers(scorecard: ScorecardResponse) {
  const battingPerformers = scorecard.innings
    .flatMap((innings) =>
      innings.batting.map((player) => ({
        ...player,
        teamName: innings.battingTeamName,
      })),
    )
    .filter((player) => player.ballsFaced > 0 || player.runs > 0)
    .sort(
      (a, b) =>
        b.runs - a.runs ||
        b.ballsFaced - a.ballsFaced,
    )
    .slice(0, 3);

  const bowlingPerformers = scorecard.innings
    .flatMap((innings) =>
      innings.bowling.map((player) => ({
        ...player,
        teamName: innings.bowlingTeamName,
      })),
    )
    .filter((player) => player.ballsBowled > 0)
    .sort(
      (a, b) =>
        b.wickets - a.wickets ||
        a.runsConceded - b.runsConceded ||
        b.ballsBowled - a.ballsBowled,
    )
    .slice(0, 3);

  return { battingPerformers, bowlingPerformers };
}


function getDeliveryLabel(delivery: DeliveryResponse): string {
  const item = delivery as DeliveryResponse & {
    runsOffBat?: number;
    extraType?: string | null;
    extraRuns?: number;
    wicket?: boolean;
  };

  const runsOffBat = item.runsOffBat ?? 0;
  const extraRuns = item.extraRuns ?? 0;
  const extraType = item.extraType ?? null;
  const wicket = item.wicket ?? false;

  if (wicket) {
    return "W";
  }

  if (extraType === "WIDE") {
    return extraRuns > 1
      ? `Wd+${extraRuns - 1}`
      : "Wd";
  }

  if (extraType === "NO_BALL") {
    return runsOffBat > 0
      ? `Nb+${runsOffBat}`
      : "Nb";
  }

  if (extraType === "BYE") {
    return extraRuns > 0 ? `B${extraRuns}` : "B";
  }

  if (extraType === "LEG_BYE") {
    return extraRuns > 0 ? `Lb${extraRuns}` : "Lb";
  }

  return String(runsOffBat);
}

function getDeliveryTitle(delivery: DeliveryResponse): string {
  const item = delivery as DeliveryResponse & {
    wicketType?: string | null;
    dismissalType?: string | null;
  };

  if (item.wicketType) {
    return item.wicketType;
  }

  if (item.dismissalType) {
    return item.dismissalType;
  }

  return getDeliveryLabel(delivery);
}

function getRetiredHurtPlayerIds(
  deliveries: DeliveryResponse[],
  batting: ScorecardResponse["innings"][number]["batting"] = [],
  strikerId?: number | null,
  nonStrikerId?: number | null,
): Set<number> {
  const retiredHurtPlayerIds = new Set<number>();

  for (const delivery of deliveries) {
    const isRetiredHurtEvent =
      delivery.wicketType === "RETIRED_HURT";

    // A batter appearing in a later delivery has returned to the crease.
    // Keep the status on the legacy retirement event itself.
    if (!isRetiredHurtEvent) {
      retiredHurtPlayerIds.delete(delivery.batterId);
      retiredHurtPlayerIds.delete(delivery.nonStrikerId);
    }

    const playerId = delivery.dismissedPlayerId;
    if (playerId == null) continue;

    if (isRetiredHurtEvent) {
      retiredHurtPlayerIds.add(playerId);
    } else if (delivery.wicketType != null) {
      retiredHurtPlayerIds.delete(playerId);
    }
  }

  // New retired-hurt events are stored on the batting scorecard row,
  // not as delivery records.
  for (const batter of batting) {
    if (!batter.dismissed && batter.dismissalType === "RETIRED_HURT") {
      retiredHurtPlayerIds.add(batter.playerId);
    }
  }

  // A retired-hurt batter shown at either end has already returned.
  if (strikerId != null) retiredHurtPlayerIds.delete(strikerId);
  if (nonStrikerId != null) retiredHurtPlayerIds.delete(nonStrikerId);

  return retiredHurtPlayerIds;
}

function getCurrentOverNumber(
  legalBalls: number,
): number {
  const completedOvers = Math.floor(
    legalBalls / 6,
  );

  // Keep the completed over visible until
  // the next legal ball is recorded.
  if (
    legalBalls > 0 &&
    legalBalls % 6 === 0
  ) {
    return completedOvers;
  }

  return completedOvers + 1;
}

function getCurrentOverDeliveries(
  deliveries: DeliveryResponse[],
  overNumber: number,
): DeliveryResponse[] {
  return deliveries.filter((delivery) => {
    const item = delivery as DeliveryResponse & {
      overNumber?: number;
    };

    return (
      item.overNumber === overNumber &&
      item.wicketType !== "RETIRED_HURT"
    );
  });
}

function getBattingPlayers(
  innings: ScorecardResponse["innings"][number],
  matchLineup: MatchLineupResponse[],
  strikerId?: number | null,
  nonStrikerId?: number | null,
) {
  const teamPlayers = matchLineup.filter(
    (player) =>
      player.teamId === innings.battingTeamId &&
      player.playing,
  );

  return teamPlayers
    .map((player) => {
      const batting = innings.batting.find(
        (batter) =>
          batter.playerId === player.playerId,
      );

      return { player, batting };
    })
    .sort((a, b) => {
      const getGroup = (
        item: (typeof teamPlayers extends never
          ? never
          : {
              player: (typeof a)["player"];
              batting: (typeof a)["batting"];
            }),
      ) => {
        if (item.batting?.dismissed) return 0;

        if (item.player.playerId === strikerId) return 1;

        if (item.player.playerId === nonStrikerId) return 2;

        if (item.batting) return 3;

        return 4;
      };

      const groupDifference =
        getGroup(a) - getGroup(b);

      if (groupDifference !== 0) {
        return groupDifference;
      }

      if (a.batting && b.batting) {
        return (
          a.batting.battingPosition -
          b.batting.battingPosition
        );
      }

      return (
        (a.player.jerseyNumber ?? 999) -
        (b.player.jerseyNumber ?? 999)
      );
    });
}

export default function ScoreDisplay() {
  const { displayToken } = useParams<{
    displayToken: string;
  }>();

  const [scorecard, setScorecard] =
    useState<ScorecardResponse | null>(null);

  const [match, setMatch] =
  useState<MatchResponse | null>(null);

  const [matchLineup, setMatchLineup] = useState<MatchLineupResponse[]>([]);

  const [deliveries, setDeliveries] = useState<
    DeliveryResponse[]>([]);

  const [reportDeliveries, setReportDeliveries] =
    useState<DeliveryResponse[]>([]);

  const [inningsState, setInningsState] =
    useState<InningsStateResponse | null>(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [lastUpdated, setLastUpdated] =
    useState<Date | null>(null);

  const [darkMode, setDarkMode] = useState(true);

  const [expandedInnings, setExpandedInnings] =
    useState<number | null>(null);

  const manuallySelectedInningsRef = useRef(false);
  const lastAutoExpandedInningsRef = useRef<number | null>(null);

  useEffect(() => {
    if (!displayToken) {
      setError("Display token is missing.");
      setLoading(false);
      return;
    }

    const token = displayToken;


  async function loadDisplay() {
      try {
        setError("");

        const access =
          await validateScoreDisplayAccess(token);

        const [
          response,
          lineupResponse,
          matchResponse,
        ] = await Promise.all([
          getMatchScorecard(access.matchId, token),
          getMatchLineup(access.matchId, token),
          getMatchById(access.matchId, token),
        ]);

        setScorecard(response);
        setMatchLineup(lineupResponse);
        setMatch(matchResponse);

        const allInningsDeliveries = await Promise.all(
          response.innings.map((innings) =>
            getInningsDeliveries(innings.inningsId, token),
          ),
        );

        setReportDeliveries(
          allInningsDeliveries.flat(),
        );

        const liveInnings = getCurrentInnings(response);

        if (liveInnings) {
          const [
            inningsDeliveries,
            currentState,
          ] = await Promise.all([
            getInningsDeliveries(liveInnings.inningsId, token),
            getInningsState(liveInnings.inningsId, token),
          ]);

          setDeliveries(inningsDeliveries);
          setInningsState(currentState);

          // Automatically expand when the active innings changes.
          // Otherwise, preserve the user's manual selection.
          const latestInningsNumber = liveInnings.inningsNumber;

          if (
            lastAutoExpandedInningsRef.current !==
            latestInningsNumber
          ) {
            lastAutoExpandedInningsRef.current =
              latestInningsNumber;

            manuallySelectedInningsRef.current = false;

            setExpandedInnings(latestInningsNumber);
          }
        } else {
          setDeliveries([]);
          setInningsState(null);

          if (response.innings.length > 0) {
            const latestInningsNumber =
              response.innings[
                response.innings.length - 1
              ].inningsNumber;

            if (
              lastAutoExpandedInningsRef.current !==
              latestInningsNumber
            ) {
              lastAutoExpandedInningsRef.current =
                latestInningsNumber;

              manuallySelectedInningsRef.current = false;

              setExpandedInnings(
                latestInningsNumber,
              );
            } else if (
              !manuallySelectedInningsRef.current
            ) {
              setExpandedInnings(
                latestInningsNumber,
              );
            }
          }
        }

        setLastUpdated(new Date());
      } catch (err) {
        setError(
          err instanceof Error
            ? err.message
            : "Unable to load live display.",
        );
      } finally {
        setLoading(false);
      }
    }

    void loadDisplay();

    const intervalId = window.setInterval(() => {
      void loadDisplay();
    }, 5000);

    return () => {
      window.clearInterval(intervalId);
    };
  }, [displayToken]);

  if (loading) {
    return (
    <div className="flex min-h-screen items-center justify-center bg-gray-950">
        <p className="text-sm text-gray-300">
          Loading live display...
        </p>
      </div>
    );
  }

  if (error && !scorecard) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-950 px-4">
        <div className="w-full max-w-md rounded-2xl border border-gray-800 bg-gray-900 p-6 text-center">
          <h1 className="text-xl font-semibold text-white">
            Unable to open live display
          </h1>

          <p className="mt-3 text-sm text-gray-400">
            {error}
          </p>
        </div>
      </div>
    );
  }

  if (!scorecard) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-950">
        <p className="text-sm text-gray-400">
          No scorecard data available.
        </p>
      </div>
    );
  }

  const liveInnings = getCurrentInnings(scorecard);

  const isSecondInnings =
    liveInnings?.inningsNumber === 2;

  const firstInnings =
    scorecard.innings.find(
      (innings) => innings.inningsNumber === 1,
    );

  const target =
    isSecondInnings && firstInnings
      ? firstInnings.totalRuns + 1
      : null;

  const runsRequired =
    target !== null && liveInnings
      ? Math.max(
          target - liveInnings.totalRuns,
          0,
        )
      : null;

  const statusLabel =
    match?.status === "COMPLETED"
      ? "MATCH COMPLETED"
      : getStatusLabel(scorecard);
  
  const currentOverNumber =
    liveInnings
      ? getCurrentOverNumber(
          liveInnings.legalBalls,
        )
      : 1;

  const currentOverDeliveries =
    getCurrentOverDeliveries(
      deliveries,
      currentOverNumber,
    );

  const strikerId =
    inningsState?.strikerId;

  const nonStrikerId =
    inningsState?.nonStrikerId;

  const currentBowlerId =
    inningsState?.currentBowlerId;

  const strikerName =
    inningsState?.strikerName ?? "—";

  const nonStrikerName =
    inningsState?.nonStrikerName ?? "—";

  const currentBowlerName =
    inningsState?.currentBowlerName ?? "—";

  const pageClasses = darkMode
    ? "min-h-screen bg-gray-950 text-white"
    : "min-h-screen bg-gray-100 text-gray-900";

  const cardClasses = darkMode
    ? "border-gray-800 bg-gray-900"
    : "border-gray-200 bg-white";

  const secondaryText = darkMode
    ? "text-gray-400"
    : "text-gray-500";

  if (match?.status === "SCHEDULED") {
    const scheduledTeams = [...match.teams].sort(
      (a, b) =>
        (a.side === "TEAM_A" ? 0 : 1) -
        (b.side === "TEAM_A" ? 0 : 1),
    );

    return (
      <div className={pageClasses}>
        <div className="mx-auto min-h-screen max-w-7xl px-3 py-4 sm:px-5 sm:py-6 lg:px-8">
          <header className="mb-6 flex items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.24em] text-slate-400">
                CrickLocal
              </p>
              <h1 className="mt-1 text-xl font-black tracking-tight text-white sm:text-2xl">
                Match Centre
              </h1>
            </div>
            <span className="rounded-full border border-amber-400/30 bg-amber-400/10 px-3 py-1.5 text-xs font-bold uppercase tracking-wider text-amber-300">
              COMING UP
            </span>
          </header>

          <section className={`overflow-hidden rounded-3xl border ${cardClasses}`}>
            <div className="px-4 py-6 sm:px-8 sm:py-8">
              <div className="text-center">
                <p className="text-sm font-bold uppercase tracking-[0.25em] text-amber-300">
                  COMING UP
                </p>

                <h2 className="mt-3 text-3xl font-black tracking-tight text-white sm:text-4xl">
                  {match.name}
                </h2>

                {match.scheduledAt && (
                  <p className="mt-2 text-sm text-slate-400">
                    Match starts{" "}
                    {new Date(match.scheduledAt).toLocaleString()}
                  </p>
                )}

                {match.venue && (
                  <p className="mt-1 text-sm text-slate-500">
                    {match.venue}
                  </p>
                )}
              </div>

              <div className="mt-8 grid grid-cols-1 items-start gap-6 md:grid-cols-[1fr_auto_1fr]">
                {scheduledTeams.map((team, index) => {
                  const teamSquad = matchLineup.filter(
                    (player) => player.teamId === team.teamId,
                  );

                  return (
                    <div
                      key={team.teamId}
                      className={`rounded-2xl border border-white/10 bg-white/[0.03] p-5 ${index === 1 ? "md:col-start-3" : "md:col-start-1"}`}
                    >
                      <div className="text-center">
                        <p className="text-xs font-bold uppercase tracking-[0.2em] text-slate-500">
                          {team.side === "TEAM_A" ? "Team A" : "Team B"}
                        </p>

                        <h3 className="mt-2 text-2xl font-black text-white">
                          {team.teamName}
                        </h3>

                        {team.shortName && (
                          <p className="mt-1 text-xs font-semibold uppercase tracking-wider text-slate-400">
                            {team.shortName}
                          </p>
                        )}
                      </div>

                      <div className="mt-5">
                        <p className="mb-3 text-xs font-bold uppercase tracking-[0.18em] text-slate-500">
                          Squad
                        </p>

                        {teamSquad.length > 0 ? (
                          <div className="space-y-2">
                            {teamSquad.map((player) => (
                              <div
                                key={player.id}
                                className="flex items-center justify-between gap-3 rounded-xl border border-white/5 bg-black/10 px-3 py-2"
                              >
                                <span className="min-w-0 truncate text-sm font-semibold text-slate-200">
                                  {player.playerName}
                                </span>

                                <span className="shrink-0 text-[11px] font-semibold text-slate-500">
                                  {[
                                    player.captain ? "C" : null,
                                    player.wicketKeeper ? "WK" : null,
                                    player.jerseyNumber !== null
                                      ? `#${player.jerseyNumber}`
                                      : null,
                                  ]
                                    .filter(Boolean)
                                    .join(" / ")}
                                </span>
                              </div>
                            ))}
                          </div>
                        ) : (
                          <p className="rounded-xl border border-dashed border-white/10 px-3 py-4 text-center text-sm text-slate-500">
                            Squad not available.
                          </p>
                        )}
                      </div>
                    </div>
                  );
                })}

                <div className="flex items-center justify-center md:col-start-2 md:row-start-1">
                  <span className="text-3xl font-black text-slate-500">
                    VS
                  </span>
                </div>
              </div>
            </div>
          </section>
        </div>
      </div>
    );
  }
  const retiredHurtPlayerIds = getRetiredHurtPlayerIds(
    deliveries,
    liveInnings?.batting ?? [],
    inningsState?.strikerId ?? null,
    inningsState?.nonStrikerId ?? null,
  );

  return (
    <div className={pageClasses}>
      <div className="mx-auto min-h-screen max-w-7xl px-3 py-4 sm:px-5 sm:py-6 lg:px-8">

      {/* Header */}
      <header className="mb-4 flex items-center justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          <img
            src="/images/logo/cricklocal-logo-light.png"
            alt="CricketLocal"
            className="h-10 w-auto shrink-0 object-contain"
          />

          <div className="min-w-0">
            {scorecard.seriesName && (
              <p className="truncate text-xs font-semibold uppercase tracking-[0.2em] text-brand-500 sm:text-sm">
                {scorecard.seriesName}
              </p>
            )}

            <h1 className="mt-1 truncate text-lg font-bold sm:text-2xl">
              {scorecard.matchName}
            </h1>
          </div>
        </div>

        <button
            type="button"
            onClick={() =>
              setDarkMode((value) => !value)
            }
            className={`shrink-0 rounded-xl border px-3 py-2 text-xs font-semibold transition ${
              darkMode
                ? "border-gray-700 bg-gray-900 text-gray-200 hover:bg-gray-800"
                : "border-gray-300 bg-white text-gray-700 hover:bg-gray-50"
            }`}
          >
            {darkMode
              ? "☀ Light"
              : "🌙 Dark"}
          </button>
        </header>

        {/* Live score hero */}
        <section
          className={`overflow-hidden rounded-3xl border ${cardClasses}`}
        >
          <div className="px-4 py-5 sm:px-8 sm:py-8">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <span
                  className={`inline-flex items-center gap-2 rounded-full px-3 py-1 text-xs font-bold ${
                    statusLabel === "LIVE"
                      ? "bg-success-500/15 text-success-500"
                      : "bg-brand-500/15 text-brand-500"
                  }`}
                >
                  {statusLabel === "LIVE" && (
                    <span className="h-2 w-2 animate-pulse rounded-full bg-success-500" />
                  )}

                  {statusLabel}
                </span>
              </div>

              <div
                className={`text-xs ${secondaryText}`}
              >
                {lastUpdated
                  ? `Updated ${lastUpdated.toLocaleTimeString()}`
                  : "Updating..."}
              </div>
            </div>

            {liveInnings && (
              <div className="mt-6 text-center">
                <p
                  className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
                >
                  Batting
                </p>

                <h2 className="mt-2 text-2xl font-bold sm:text-4xl">
                  {liveInnings.battingTeamName}
                </h2>

                <div className="mt-4">
                  <span className="text-5xl font-black tracking-tight sm:text-7xl">
                    {liveInnings.totalRuns}
                    <span className="mx-1">
                      /
                    </span>
                    {liveInnings.wickets}
                  </span>
                </div>

                <p
                  className={`mt-3 text-base font-semibold sm:text-xl ${secondaryText}`}
                >
                  {formatOvers(
                    liveInnings.legalBalls,
                  )}{" "}
                  overs
                </p>
              </div>
            )}

            {liveInnings && (
              <div className="mt-7 grid grid-cols-2 gap-3 sm:gap-4">
                <div
                  className={`rounded-2xl border p-4 text-center ${cardClasses}`}
                >
                  <p
                    className={`text-xs uppercase tracking-wide ${secondaryText}`}
                  >
                    Batting
                  </p>

                  <p className="mt-1 truncate text-sm font-bold sm:text-lg">
                    {liveInnings.battingTeamName}
                  </p>
                </div>

                <div
                  className={`rounded-2xl border p-4 text-center ${cardClasses}`}
                >
                  <p
                    className={`text-xs uppercase tracking-wide ${secondaryText}`}
                  >
                    Bowling
                  </p>

                  <p className="mt-1 truncate text-sm font-bold sm:text-lg">
                    {liveInnings.bowlingTeamName}
                  </p>
                </div>
              </div>
            )}
          </div>

          {/* Chase panel */}
          {isSecondInnings &&
            liveInnings?.status !== "COMPLETED" &&
            target !== null &&
            runsRequired !== null &&
            liveInnings && (
              <div className="border-t border-gray-800 px-4 py-5 text-center sm:px-8">
                {runsRequired > 0 ? (
                  <>
                    <p
                      className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
                    >
                      Chasing
                    </p>

                    <p className="mt-2 text-xl font-bold sm:text-2xl">
                      {liveInnings.battingTeamName} need{" "}
                      <span className="text-brand-500">
                        {runsRequired}
                      </span>{" "}
                      runs to win
                    </p>

                    <p
                      className={`mt-1 text-sm ${secondaryText}`}
                    >
                      Target {target}
                    </p>
                  </>
                ) : (
                  <>
                    <p className="text-xl font-bold text-success-500 sm:text-2xl">
                      Target reached
                    </p>

                    <p
                      className={`mt-1 text-sm ${secondaryText}`}
                    >
                      {liveInnings.battingTeamName} have
                      completed the chase.
                    </p>
                  </>
                )}
              </div>
            )}
        </section>
          {match?.status === "COMPLETED" &&
            scorecard.result && (
              <div className="border-t border-success-500/20 px-4 py-5 text-center sm:px-8">
                <p className="text-xs font-semibold uppercase tracking-widest text-success-500">
                  MATCH COMPLETED
                </p>

                <p className="mt-2 text-xl font-bold text-success-500 sm:text-2xl">
                  {scorecard.result.resultText ?? "Match completed"}
                </p>
              </div>
            )}
        
            {match?.status === "COMPLETED" && (
              <section className="rounded-xl border border-amber-300 bg-gradient-to-r from-amber-100 via-yellow-50 to-amber-100 p-5 text-amber-950 shadow-sm">
                <p className="text-xs font-bold uppercase tracking-[0.2em] text-amber-800">
                  Match Award
                </p>
                <h2 className="mt-1 text-lg font-bold">
                  Man of the Match
                </h2>

                {scorecard.manOfTheMatch ? (
                  <div className="mt-3 flex flex-col items-center gap-3 sm:flex-row sm:text-left">
                    {scorecard.manOfTheMatch.photoUrl && (
                      <img
                        src={`${API_BASE_URL}${scorecard.manOfTheMatch.photoUrl}`}
                        alt={scorecard.manOfTheMatch.playerName}
                        className="h-24 w-24 rounded-full border-4 border-amber-300 bg-white object-cover shadow-md"
                        onError={(event) => event.currentTarget.remove()}
                      />
                    )}
                    <div>
                      <p className="text-xs font-bold uppercase tracking-wider text-amber-800">Congratulations!</p>
                      <p className="mt-1 text-2xl font-extrabold">
                        {scorecard.manOfTheMatch.playerName}
                      </p>
                      {scorecard.manOfTheMatch.reason && (
                        <p className="mt-1 text-sm text-amber-900">
                          {scorecard.manOfTheMatch.reason}
                        </p>
                      )}
                    {(scorecard.manOfTheMatch.finalizedByName ||
                      formatAwardDate(scorecard.manOfTheMatch.finalizedAt)) && (
                      <p className="mt-2 text-xs text-amber-800">
                        {scorecard.manOfTheMatch.finalizedByName
                          ? `Finalised by ${scorecard.manOfTheMatch.finalizedByName}`
                          : "Award finalised"}
                        {formatAwardDate(scorecard.manOfTheMatch.finalizedAt)
                          ? ` · ${formatAwardDate(scorecard.manOfTheMatch.finalizedAt)}`
                          : ""}
                      </p>
                    )}
                    </div>
                  </div>
                ) : (
                  <p className="mt-2 text-sm text-amber-800">
                    Man of the Match has not been announced yet.
                  </p>
                )}
              </section>
            )}

            {match?.status === "COMPLETED" && scorecard && (() => {
              const { battingPerformers, bowlingPerformers } =
                getTopPerformers(scorecard);

              return (
                <section className="rounded-xl border border-gray-800 bg-[#111827] p-4 text-white shadow-sm">
                  <h2 className="mb-4 text-lg font-bold text-center">
                    Top 3 Match Performers
                  </h2>

                  <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                    <div>
                      <h3 className="mb-2 font-semibold text-center">Top Batters</h3>
                      {battingPerformers.length === 0 ? (
                        <p className="text-sm text-gray-500">
                          No batting statistics available.
                        </p>
                      ) : (
                        <ol className="space-y-2">
                          {battingPerformers.map((player, index) => (
                            <li
                              key={`${player.inningsId}-${player.playerId}`}
                              className="rounded-lg border border-gray-800 bg-[#0b1220] p-3"
                            >
                              <div className="font-medium">
                                {index + 1}. {player.playerName}
                              </div>
                              <div className="text-sm text-gray-400">
                                {player.teamName} · {player.runs} runs
                                ({player.ballsFaced} balls) ·
                                {` ${player.fours} fours, ${player.sixes} sixes`}
                              </div>
                            </li>
                          ))}
                        </ol>
                      )}
                    </div>

                    <div>
                      <h3 className="mb-2 font-semibold text-center">Top Bowlers</h3>
                      {bowlingPerformers.length === 0 ? (
                        <p className="text-sm text-gray-500">
                          No bowling statistics available.
                        </p>
                      ) : (
                        <ol className="space-y-2">
                          {bowlingPerformers.map((player, index) => (
                            <li
                              key={`${player.inningsId}-${player.playerId}`}
                              className="rounded-lg border border-gray-800 bg-[#0b1220] p-3"
                            >
                              <div className="font-medium">
                                {index + 1}. {player.playerName}
                              </div>
                              <div className="text-sm text-gray-400">
                                {player.teamName} · {player.wickets} wickets ·
                                {` ${player.runsConceded} runs conceded`}
                                {` · ${player.overs} overs`}
                              </div>
                            </li>
                          ))}
                        </ol>
                      )}
                    </div>
                  </div>
                </section>
              );
            })()}

        {/* Current Players */}
        {match?.status !== "COMPLETED" && liveInnings && (
          <section className="mt-4 grid grid-cols-1 gap-4 md:grid-cols-3">
            <div className="md:col-span-3">
              <p
                className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
              >
                Batting — {liveInnings.battingTeamName}
              </p>
            </div>

            {/* Striker */}
            <div
              className={`rounded-2xl border p-5 ${cardClasses}`}
            >
              <p
                className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
              >
                Striker
              </p>

              <h3 className="mt-2 truncate text-xl font-bold">
                {strikerName}
              </h3>

              {strikerId &&
                liveInnings.batting && (
                  (() => {
                    const batter =
                      liveInnings.batting.find(
                        (player) => player.playerId === strikerId,
                    );

                    if (!batter) {
                      return null;
                    }

                    return (
                      <div className="mt-4 grid grid-cols-3 gap-2">
                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Runs
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.runs}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Balls
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.ballsFaced}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            SR
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.ballsFaced > 0
                              ? (
                                  (batter.runs /
                                    batter.ballsFaced) *
                                  100
                                ).toFixed(1)
                              : "0.0"}
                          </p>
                        </div>
                      </div>
                    );
                  })()
                )}
            </div>

            {/* Non-striker */}
            <div
              className={`rounded-2xl border p-5 ${cardClasses}`}
            >
              <p
                className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
              >
                Non-Striker
              </p>

              <h3 className="mt-2 truncate text-xl font-bold">
                {nonStrikerName}
              </h3>

              {nonStrikerId &&
                liveInnings.batting && (
                  (() => {
                    const batter =
                      liveInnings.batting.find(
                        (player) =>
                          player.playerId ===
                          nonStrikerId,
                      );

                    if (!batter) {
                      return null;
                    }

                    return (
                      <div className="mt-4 grid grid-cols-3 gap-2">
                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Runs
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.runs}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Balls
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.ballsFaced}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            SR
                          </p>

                          <p className="mt-1 text-lg font-bold">
                            {batter.ballsFaced > 0
                              ? (
                                  (batter.runs /
                                    batter.ballsFaced) *
                                  100
                                ).toFixed(1)
                              : "0.0"}
                          </p>
                        </div>
                      </div>
                    );
                  })()
                )}
            </div>
            <div className="md:col-span-3">
              <p
                className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
              >
                Bowling — {liveInnings.bowlingTeamName}
              </p>
            </div>

            {/* Current Bowler */}
            <div
              className={`rounded-2xl border p-5 md:col-span-3 ${cardClasses}`}
            >
              <p
                className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
              >
                Current Bowler
              </p>

              <h3 className="mt-2 truncate text-xl font-bold">
                {currentBowlerName}
              </h3>

              {currentBowlerId &&
                liveInnings.bowling && (
                  (() => {
                    const bowler =
                      liveInnings.bowling.find(
                        (player) =>
                          player.playerId ===
                          currentBowlerId,
                      );

                    if (!bowler) {
                      return null;
                    }

                    return (
                      <>
                        <div className="mt-4 grid grid-cols-3 gap-2">
                          <div>
                            <p
                              className={`text-xs ${secondaryText}`}
                            >
                              Overs
                            </p>

                            <p className="mt-1 text-lg font-bold">
                              {bowler.overs}
                            </p>
                          </div>

                          <div>
                            <p
                              className={`text-xs ${secondaryText}`}
                            >
                              Runs
                            </p>

                            <p className="mt-1 text-lg font-bold">
                              {bowler.runsConceded}
                            </p>
                          </div>

                          <div>
                            <p
                              className={`text-xs ${secondaryText}`}
                            >
                              Wkts
                            </p>

                            <p className="mt-1 text-lg font-bold">
                              {bowler.wickets}
                            </p>
                          </div>
                        </div>

                        <p
                          className={`mt-3 text-xs ${secondaryText}`}
                        >
                          Economy{" "}
                          {bowler.ballsBowled > 0
                            ? (
                                (bowler.runsConceded /
                                  bowler.ballsBowled) *
                                6
                              ).toFixed(1)
                            : "0.0"}
                        </p>
                      </>
                    );
                  })()
                )}
            </div>
            {/* Bowling Figures */}
            <div className="md:col-span-3">
              <div className="mb-3 flex items-center justify-between">
                <h3 className="text-base font-bold sm:text-lg">
                  Bowling Figures
                </h3>

                <span className={`text-xs ${secondaryText}`}>
                  {liveInnings.bowling?.filter(
                    (player) => player.ballsBowled > 0,
                  ).length ?? 0}{" "}
                  bowlers
                </span>
              </div>

              {liveInnings.bowling &&
              liveInnings.bowling.filter(
                (player) => player.ballsBowled > 0,
              ).length > 0 ? (
                <div className="overflow-x-auto rounded-xl border border-gray-800">
                  <table className="w-full min-w-[700px] text-left">
                    <thead
                      className={
                        darkMode
                          ? "bg-gray-800/70"
                          : "bg-gray-50"
                      }
                    >
                      <tr>
                        <th className="px-3 py-3 text-xs font-semibold uppercase tracking-wide">
                          Bowler
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          O
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          M
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          R
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          W
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          Extras
                        </th>

                        <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                          Econ
                        </th>
                      </tr>
                    </thead>

                    <tbody>
                      {liveInnings.bowling
                        .filter(
                          (player) => player.ballsBowled > 0,
                        )
                        .map((player) => {
                          const economy =
                            player.ballsBowled > 0
                              ? (
                                  (player.runsConceded /
                                    player.ballsBowled) *
                                  6
                                ).toFixed(1)
                              : "0.0";

                          const extras =
                            player.wides + player.noBalls;

                          return (
                            <tr
                              key={player.id}
                              className={
                                darkMode
                                  ? "border-t border-gray-800"
                                  : "border-t border-gray-200"
                              }
                            >
                              <td className="px-3 py-3">
                                <span className="font-semibold">
                                  {player.playerName}
                                </span>

                                {player.playerId ===
                                  currentBowlerId && (
                                  <span className="ml-2 rounded-full bg-brand-500/15 px-2 py-0.5 text-[10px] font-bold text-brand-500">
                                    CURRENT
                                  </span>
                                )}
                              </td>

                              <td
                                className={`px-3 py-3 text-right ${secondaryText}`}
                              >
                                {player.overs}
                              </td>

                              <td
                                className={`px-3 py-3 text-right ${secondaryText}`}
                              >
                                {player.maidens}
                              </td>

                              <td className="px-3 py-3 text-right font-bold">
                                {player.runsConceded}
                              </td>

                              <td className="px-3 py-3 text-right font-bold">
                                {player.wickets}
                              </td>

                              <td
                                className={`px-3 py-3 text-right ${secondaryText}`}
                              >
                                {extras}
                              </td>

                              <td className="px-3 py-3 text-right font-semibold">
                                {economy}
                              </td>
                            </tr>
                          );
                        })}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className={`text-sm ${secondaryText}`}>
                  No bowling data available.
                </p>
              )}
            </div>
          </section>
        )}

        {/* Current Over */}
        {match?.status !== "COMPLETED" && liveInnings && (
          <section
            className={`mt-4 rounded-2xl border p-5 ${cardClasses}`}
          >
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p
                  className={`text-xs font-semibold uppercase tracking-widest ${secondaryText}`}
                >
                  Current Over
                </p>

                <h2 className="mt-1 text-2xl font-black">
                  Over {currentOverNumber}
                </h2>
              </div>

              <div className="text-right">
                <p
                  className={`text-xs ${secondaryText}`}
                >
                  Over Runs
                </p>

                <p className="mt-1 text-2xl font-black">
                  {currentOverDeliveries.reduce(
                    (total, delivery) =>
                      total +
                      getDeliveryRuns(
                        delivery,
                      ),
                    0,
                  )}
                </p>
              </div>
            </div>

            <div className="mt-5 flex flex-wrap gap-3">
              {currentOverDeliveries.length >
              0 ? (
                currentOverDeliveries.map(
                  (delivery, index) => {
                    const label =
                      getDeliveryLabel(
                        delivery,
                      );

                    const title =
                      getDeliveryTitle(
                        delivery,
                      );

                    return (
                      <div
                        key={
                          delivery.id ??
                          `${currentOverNumber}-${index}`
                        }
                        title={title}
                        className={`flex h-12 min-w-12 items-center justify-center rounded-full border px-3 text-sm font-black ${
                          label === "W"
                            ? "border-red-500 bg-red-500/15 text-red-500"
                            : label.startsWith("Wd")
                              ? "border-yellow-500 bg-yellow-500/15 text-yellow-500"
                              : label.startsWith("Nb")
                                ? "border-orange-500 bg-orange-500/15 text-orange-500"
                                : label.startsWith("B") ||
                                    label.startsWith("Lb")
                                  ? "border-blue-500 bg-blue-500/15 text-blue-500"
                                  : "border-gray-700 bg-gray-800 text-white"
                        }`}
                      >
                        {label}
                      </div>
                    );
                  },
                )
              ) : (
                <p
                  className={`text-sm ${secondaryText}`}
                >
                  No deliveries recorded in this over yet.
                </p>
              )}
            </div>

            <div className="mt-4 grid grid-cols-1 gap-2 text-sm sm:grid-cols-3">
              <div
                className={`rounded-xl border p-3 ${cardClasses}`}
              >
                <span
                  className={secondaryText}
                >
                  Ball
                </span>

                <span className="ml-2 font-bold">
                  {currentOverDeliveries.length}
                </span>
              </div>

              <div
                className={`rounded-xl border p-3 ${cardClasses}`}
              >
                <span
                  className={secondaryText}
                >
                  Legal balls
                </span>

                <span className="ml-2 font-bold">
                  {inningsState?.legalBallsInOver ??
                    0}
                </span>
              </div>

              <div
                className={`rounded-xl border p-3 ${cardClasses}`}
              >
                <span
                  className={secondaryText}
                >
                  Over
                </span>

                <span className="ml-2 font-bold">
                  {currentOverNumber}
                </span>
              </div>
            </div>
          </section>
        )}

        {/* Single combined over review for current or selected innings */}
        <div className="mt-4">
          <OverByOverReview
            innings={scorecard.innings}
            deliveries={reportDeliveries}
            currentInningsId={liveInnings?.inningsId ?? null}
            theme={darkMode ? "dark" : "light"}
          />
        </div>

        {/* Innings */}
        <section className="mt-4 space-y-3">
          {scorecard.innings.map(
            (innings) => {
              const expanded =
                expandedInnings ===
                innings.inningsNumber;

              return (
                <div
                  key={innings.inningsId}
                  className={`overflow-hidden rounded-2xl border ${cardClasses}`}
                >
                  {/* Innings Header */}
                  <button
                    type="button"
                    onClick={() => {
                      manuallySelectedInningsRef.current = true;

                      setExpandedInnings(
                        expanded ? null : innings.inningsNumber,
                      );
                    }}
                    className="flex w-full items-center justify-between gap-4 px-4 py-4 text-left sm:px-6"
                  >
                    <div className="min-w-0">
                      <p
                        className={`text-xs uppercase tracking-wide ${secondaryText}`}
                      >
                        Innings{" "}
                        {innings.inningsNumber}
                      </p>

                      <p className="mt-1 truncate text-base font-bold sm:text-xl">
                        {innings.battingTeamName}
                      </p>
                    </div>

                    <div className="flex shrink-0 items-center gap-3">
                      <div className="text-right">
                        <p className="text-lg font-black sm:text-2xl">
                          {innings.totalRuns}/
                          {innings.wickets}
                        </p>

                        <p
                          className={`text-xs ${secondaryText}`}
                        >
                          {formatOvers(innings.legalBalls)} /{" "}
                          {match?.totalOvers ?? "—"} overs
                        </p>
                      </div>

                      <span
                        className={`text-lg transition-transform ${
                          expanded
                            ? "rotate-180"
                            : ""
                        }`}
                      >
                        ▼
                      </span>
                    </div>
                  </button>

                  {/* Expanded Innings */}
                  {expanded && (
                    <div className="border-t border-gray-800 px-4 py-5 sm:px-6">
                     {/* Short Runs Audit History */}
                      {innings.shortRunAdjustments.length > 0 && (
                        <div className="mb-6 rounded-xl border border-gray-800 p-4">
                          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
                            <h3 className="text-base font-bold sm:text-lg">
                              Short Runs Audit History
                            </h3>

                            <span className="rounded-lg bg-red-500/10 px-3 py-2 text-sm font-bold text-red-500">
                              Total Deducted: -
                              {innings.shortRunAdjustments
                                .filter((item) => !item.reversed)
                                .reduce(
                                  (total, item) =>
                                    total + item.runsDeducted,
                                  0,
                                )}
                            </span>
                          </div>

                          <div className="overflow-x-auto">
                            <table className="w-full min-w-[650px] text-left">
                              <thead>
                                <tr>
                                  {[
                                    "Over",
                                    "Runs",
                                    "Reason",
                                    "Date / Time",
                                    "Status",
                                  ].map((heading) => (
                                    <th
                                      key={heading}
                                      className="px-3 py-3 text-xs font-semibold uppercase tracking-wide"
                                    >
                                      {heading}
                                    </th>
                                  ))}
                                </tr>
                              </thead>

                              <tbody>
                                {innings.shortRunAdjustments.map(
                                  (adjustment) => (
                                    <tr
                                      key={adjustment.id}
                                      className={
                                        darkMode
                                          ? "border-t border-gray-800"
                                          : "border-t border-gray-200"
                                      }
                                    >
                                      <td className="px-3 py-3">
                                        {adjustment.overNumber ?? "—"}
                                      </td>

                                      <td className="px-3 py-3 font-bold">
                                        -{adjustment.runsDeducted}
                                      </td>

                                      <td className="px-3 py-3">
                                        {adjustment.reason || "Short Runs"}
                                      </td>

                                      <td className="px-3 py-3 text-sm">
                                        {adjustment.createdAt
                                          ? new Date(
                                              adjustment.createdAt,
                                            ).toLocaleString()
                                          : "—"}
                                      </td>

                                      <td className="px-3 py-3">
                                        {adjustment.reversed ? (
                                          <span className="font-semibold text-gray-400">
                                            REVERSED
                                          </span>
                                        ) : (
                                          <span className="font-semibold text-red-500">
                                            ACTIVE
                                          </span>
                                        )}
                                      </td>
                                    </tr>
                                  ),
                                )}
                              </tbody>
                            </table>
                          </div>
                        </div>
                      )}
                      {/* Extras Breakdown */}
                      {(() => {
                        const inningsDeliveries =
                          reportDeliveries.filter(
                            (delivery) =>
                              delivery.inningsId === innings.inningsId,
                          );

                        const extras =
                          getExtrasBreakdown(inningsDeliveries);

                        return (
                          <div className="mb-6 rounded-xl border border-gray-800 p-4">
                            <h3 className="mb-3 text-base font-bold">
                              Extras Breakdown
                            </h3>

                            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
                              {[
                                ["Byes", extras.byes],
                                ["Leg-byes", extras.legByes],
                                ["Wides", extras.wides],
                                ["No-balls", extras.noBalls],
                                ["Penalty", extras.penalty],
                                ["Total Extras", extras.total],
                              ].map(([label, value]) => (
                                <div key={label}>
                                  <p className={`text-xs ${secondaryText}`}>
                                    {label}
                                  </p>
                                  <p className="mt-1 text-lg font-bold">
                                    {value}
                                  </p>
                                </div>
                              ))}
                            </div>
                          </div>
                        );
                      })()}

                      {/* Innings Summary */}
                      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Score
                          </p>

                          <p className="mt-1 text-xl font-bold">
                            {innings.totalRuns}/
                            {innings.wickets}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Overs
                          </p>

                          <p className="mt-1 text-xl font-bold">
                            {formatOvers(innings.legalBalls)} /{" "}
                            {match?.totalOvers ?? "—"} overs
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Status
                          </p>

                          <p className="mt-1 text-sm font-bold">
                            {innings.status}
                          </p>
                        </div>

                        <div>
                          <p
                            className={`text-xs ${secondaryText}`}
                          >
                            Bowling
                          </p>

                          <p className="mt-1 truncate text-sm font-bold">
                            {innings.bowlingTeamName}
                          </p>
                        </div>
                      </div>

                      {/* Batting Scorecard */}
                      <div className="mt-6">
                        <div className="mb-3 flex items-center justify-between">
                          <h3 className="text-base font-bold sm:text-lg">
                            Batting
                          </h3>

                          <span
                            className={`text-xs ${secondaryText}`}
                          >
                            {getBattingPlayers(
                                innings,
                                matchLineup,
                                innings.inningsId === liveInnings?.inningsId
                                  ? inningsState?.strikerId
                                  : null,
                                innings.inningsId === liveInnings?.inningsId
                                  ? inningsState?.nonStrikerId
                                  : null,
                              )
                              .length} players
                          </span>
                        </div>

                        {getBattingPlayers(
                            innings,
                            matchLineup,
                            innings.inningsId === liveInnings?.inningsId
                              ? inningsState?.strikerId
                              : null,
                            innings.inningsId === liveInnings?.inningsId
                              ? inningsState?.nonStrikerId
                              : null,
                          ).length > 0 ? (
                          <div className="overflow-x-auto rounded-xl border border-gray-800">
                            <table className="w-full min-w-[650px] text-left">
                              <thead
                                className={
                                  darkMode
                                    ? "bg-gray-800/70"
                                    : "bg-gray-50"
                                }
                              >
                                <tr>
                                  <th className="px-3 py-3 text-xs font-semibold uppercase tracking-wide">
                                    Player
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    R
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    B
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    4s
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    6s
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    SR
                                  </th>

                                  <th className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide">
                                    Status
                                  </th>
                                </tr>
                              </thead>

                              <tbody>
                                {getBattingPlayers(
                                innings,
                                matchLineup,
                                innings.inningsId === liveInnings?.inningsId
                                  ? inningsState?.strikerId
                                  : null,
                                innings.inningsId === liveInnings?.inningsId
                                  ? inningsState?.nonStrikerId
                                  : null,
                              ).map(({ player: lineupPlayer, batting }) => {
                                    const strikeRate =
                                      batting && batting.ballsFaced > 0
                                        ? (
                                            (batting.runs /
                                              batting.ballsFaced) *
                                            100
                                          ).toFixed(1)
                                        : "0.0";

                                    const isStriker =
                                      batting &&
                                      innings.inningsId ===
                                        liveInnings?.inningsId &&
                                      lineupPlayer.playerId === strikerId;

                                    const isNonStriker =
                                      batting &&
                                      innings.inningsId ===
                                        liveInnings?.inningsId &&
                                      lineupPlayer.playerId === nonStrikerId;

                                      const isRetiredHurt =
                                          retiredHurtPlayerIds.has(lineupPlayer.playerId);

                                    return (
                                      <tr
                                        key={lineupPlayer.id}
                                        className={
                                          darkMode
                                            ? "border-t border-gray-800"
                                            : "border-t border-gray-200"
                                        }
                                      >
                                        <td className="px-3 py-3">
                                        <div className="flex items-center gap-2">
                                          <span className="font-semibold">
                                            {lineupPlayer.playerName}
                                          </span>

                                          {isStriker && (
                                            <span className="rounded-full bg-brand-500/15 px-2 py-0.5 text-[10px] font-bold text-brand-500">
                                              STRIKER
                                            </span>
                                          )}

                                          {isNonStriker && (
                                            <span className="rounded-full bg-gray-500/15 px-2 py-0.5 text-[10px] font-bold text-gray-400">
                                              NON-STRIKER
                                            </span>
                                          )}
                                        </div>

                                        {isRetiredHurt && (
                                          <div
                                            className={`mt-1 text-xs font-semibold ${secondaryText}`}
                                          >
                                            RETIRED HURT
                                          </div>
                                        )}

                                        {batting?.dismissed &&
                                          batting.dismissalType && (
                                            <div
                                              className={`mt-1 text-xs ${secondaryText}`}
                                            >
                                              {batting.dismissalType}

                                              {batting.dismissedByPlayerName
                                                ? ` · ${batting.dismissedByPlayerName}`
                                                : ""}
                                            </div>
                                          )}
                                      </td>

                                        <td className="px-3 py-3 text-right font-bold">
                                          {batting ? batting.runs : "—"}
                                        </td>

                                        <td
                                          className={`px-3 py-3 text-right ${secondaryText}`}
                                        >
                                          {batting ? batting.ballsFaced : "—"}
                                        </td>

                                        <td
                                          className={`px-3 py-3 text-right ${secondaryText}`}
                                        >
                                          {batting ? batting.fours : "—"}
                                        </td>

                                        <td
                                          className={`px-3 py-3 text-right ${secondaryText}`}
                                        >
                                          {batting ? batting.sixes : "—"}
                                        </td>

                                        <td className="px-3 py-3 text-right font-semibold">
                                          {batting ? strikeRate : "—"}
                                        </td>

                                        <td className="px-3 py-3 text-right">
                                        {!batting ? (
                                          <span className="text-xs font-semibold uppercase text-gray-400">
                                            YET TO BAT
                                          </span>
                                        ) : isRetiredHurt ? (
                                          <span className="text-xs font-semibold text-amber-500">
                                            RETIRED HURT
                                          </span>
                                        ) : batting.dismissed ? (
                                          <span className="text-xs font-semibold text-red-500">
                                            OUT
                                          </span>
                                        ) : (
                                          <span className="text-xs font-semibold text-success-500">
                                            NOT OUT
                                          </span>
                                        )}

                                        </td>
                                      </tr>
                                    );
                                  },
                                )}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          <p
                            className={`text-sm ${secondaryText}`}
                          >
                            No batting data available.
                          </p>
                        )}
                      </div>
                    
                  
                  {/* Bowling Scorecard */}
                      <div className="mt-6">
                        <h3 className="mb-3 text-base font-bold sm:text-lg">
                          Bowling Scorecard
                        </h3>

                        {innings.bowling.filter(
                          (player) => player.ballsBowled > 0,
                        ).length > 0 ? (
                          <div className="overflow-x-auto rounded-xl border border-gray-800">
                            <table className="w-full min-w-[650px] text-left">
                              <thead
                                className={
                                  darkMode
                                    ? "bg-gray-800/70"
                                    : "bg-gray-50"
                                }
                              >
                                <tr>
                                  {["Bowler", "O", "M", "R", "W", "WD", "NB", "ECO"].map(
                                    (heading) => (
                                      <th
                                        key={heading}
                                        className="px-3 py-3 text-right text-xs font-semibold uppercase tracking-wide first:text-left"
                                      >
                                        {heading}
                                      </th>
                                    ),
                                  )}
                                </tr>
                              </thead>
                              <tbody>
                                {innings.bowling
                                  .filter((player) => player.ballsBowled > 0)
                                  .map((player) => {
                                    const economy =
                                      player.ballsBowled > 0
                                        ? (
                                            (player.runsConceded /
                                              player.ballsBowled) *
                                            6
                                          ).toFixed(2)
                                        : "0.00";

                                    return (
                                      <tr
                                        key={player.id}
                                        className={
                                          darkMode
                                            ? "border-t border-gray-800"
                                            : "border-t border-gray-200"
                                        }
                                      >
                                        <td className="px-3 py-3 font-semibold">
                                          {player.playerName}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {player.overs}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {player.maidens}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {player.runsConceded}
                                        </td>
                                        <td className="px-3 py-3 text-right font-bold">
                                          {player.wickets}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {player.wides}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {player.noBalls}
                                        </td>
                                        <td className="px-3 py-3 text-right">
                                          {economy}
                                        </td>
                                      </tr>
                                    );
                                  })}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          <p className={`text-sm ${secondaryText}`}>
                            No bowling data available.
                          </p>
                        )}
                      </div>
                      
                      {/* Fall of Wickets */}
                      <div className="mt-6">
                        <h3 className="mb-3 text-base font-bold sm:text-lg">
                          Fall of Wickets
                        </h3>

                        {innings.fallOfWickets.length > 0 ? (
                          <div className="overflow-x-auto rounded-xl border border-gray-800">
                            <table className="w-full min-w-[520px] text-left">
                              <thead
                                className={
                                  darkMode
                                    ? "bg-gray-800/70"
                                    : "bg-gray-50"
                                }
                              >
                                <tr>
                                  {["Wkt", "Score", "Batter", "Over", "Dismissal", "Bowler"].map(
                                    (heading) => (
                                      <th
                                        key={heading}
                                        className="px-3 py-3 text-xs font-semibold uppercase tracking-wide"
                                      >
                                        {heading}
                                      </th>
                                    ),
                                  )}
                                </tr>
                              </thead>
                              <tbody>
                                {innings.fallOfWickets.map((wicket) => (
                                  <tr
                                    key={wicket.id}
                                    className={
                                      darkMode
                                        ? "border-t border-gray-800"
                                        : "border-t border-gray-200"
                                    }
                                  >
                                    <td className="px-3 py-3 font-bold">
                                      {wicket.wicketNumber}
                                    </td>
                                    <td className="px-3 py-3 font-semibold">
                                      {wicket.score}
                                    </td>
                                    <td className="px-3 py-3">
                                      {wicket.dismissedPlayerName}
                                    </td>
                                    <td className="px-3 py-3">
                                      {`${wicket.overNumber}.${wicket.ballInOver}`}
                                    </td>
                                    <td className="px-3 py-3">
                                      {wicket.wicketType}
                                    </td>
                                    <td className="px-3 py-3">
                                      {wicket.bowlerName ?? "—"}
                                    </td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          
                          <p className={`text-sm ${secondaryText}`}>
                            No wickets recorded.
                          </p>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              );
            },
          )}
        </section>

        {/* Refresh indicator */}
        <div
          className={`mt-5 text-center text-xs ${secondaryText}`}
        >
          Live display refreshes automatically every 5 seconds
        </div>
      </div>
    </div>
  );
}

