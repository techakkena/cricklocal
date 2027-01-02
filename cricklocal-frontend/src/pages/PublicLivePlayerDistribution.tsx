import { useEffect, useState } from "react";
import { useParams } from "react-router";
import {
  getPublicLivePlayerDistribution,
  type PublicLivePlayerDistributionResponse,
} from "../api/playerDistributionApi";

const cardClass =
  "rounded-2xl border border-gray-200 bg-white p-5 shadow-sm";

export default function PublicLivePlayerDistribution() {
  const { token = "" } = useParams<{ token: string }>();
  const [snapshot, setSnapshot] =
    useState<PublicLivePlayerDistributionResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    const refresh = async () => {
      try {
        const result = await getPublicLivePlayerDistribution(token);
        if (!cancelled) {
          setSnapshot(result);
          setError("");
        }
      } catch (refreshError) {
        if (!cancelled) {
          setError(
            refreshError instanceof Error
              ? refreshError.message
              : "This live distribution link is unavailable.",
          );
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    if (token) void refresh();
    const intervalId = window.setInterval(() => void refresh(), 2500);

    return () => {
      cancelled = true;
      window.clearInterval(intervalId);
    };
  }, [token]);

  if (loading) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-gray-50 px-4 dark:bg-gray-950">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          Loading live player distribution...
        </p>
      </main>
    );
  }

  if (error || !snapshot) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-gray-50 px-4 dark:bg-gray-950">
        <div className="max-w-md rounded-2xl border border-gray-200 bg-white p-8 text-center dark:border-gray-800 dark:bg-gray-900">
          <h1 className="text-xl font-semibold text-gray-800 dark:text-white">
            Live distribution unavailable
          </h1>
          <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
            {error || "This live distribution link is not active."}
          </p>
          <p className="mt-5 text-xs text-gray-400">
            Ask the organizer for a new Player Distribution link.
          </p>
        </div>
      </main>
    );
  }

  const teamPicks = (side: "A" | "B") =>
    snapshot.picks.filter((pick) => pick.side === side);

  const renderTeam = (side: "A" | "B") => {
    const teamName = side === "A" ? snapshot.teamAName : snapshot.teamBName;
    const captainName =
      side === "A" ? snapshot.captainAName : snapshot.captainBName;
    const picks = teamPicks(side);

    return (
      <section className={cardClass}>
        <div className="flex items-start justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-gray-400">
              Team {side}
            </p>
            <h2 className="mt-1 text-xl font-bold text-gray-900 dark:text-white">
              {teamName || "Team not selected"}
            </h2>
            <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
              Captain: <span className="font-medium text-gray-800 dark:text-gray-200">{captainName || "To be announced"}</span>
            </p>
          </div>
          <div className="rounded-xl bg-brand-50 px-3 py-2 text-center dark:bg-brand-500/10">
            <p className="text-2xl font-bold text-brand-600 dark:text-brand-400">
              {picks.length + (captainName ? 1 : 0)}
            </p>
            <p className="text-[10px] uppercase tracking-wide text-brand-600 dark:text-brand-400">
              Players
            </p>
          </div>
        </div>

        <div className="mt-4 space-y-2">
          {captainName && (
            <div className="flex items-center justify-between rounded-lg bg-amber-50 px-3 py-2 dark:bg-amber-500/10">
              <div>
                <p className="text-sm font-semibold text-gray-800 dark:text-gray-100">
                  {captainName}
                </p>
                <p className="text-xs text-amber-700 dark:text-amber-300">
                  Captain
                </p>
              </div>
              <span className="text-[10px] font-bold text-amber-700 dark:text-amber-300">
                CAPTAIN
              </span>
            </div>
          )}
          {picks.map((pick) => (
            <div
              key={pick.pickNumber}
              className="flex items-center justify-between gap-3 rounded-lg border border-gray-100 px-3 py-2 dark:border-gray-800"
            >
              <div className="min-w-0">
                <p className="truncate text-sm font-medium text-gray-800 dark:text-gray-100">
                  {pick.pickNumber}. {pick.playerName}
                </p>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  {pick.category}
                </p>
              </div>
              <span className="shrink-0 text-xs font-semibold text-gray-500 dark:text-gray-400">
                #{pick.jerseyNumber}
              </span>
            </div>
          ))}
          {!captainName && picks.length === 0 && (
            <p className="py-6 text-center text-sm text-gray-400">
              Waiting for team details...
            </p>
          )}
          {captainName && picks.length === 0 && (
            <p className="py-5 text-center text-sm text-gray-400">
              Waiting for the first player pick...
            </p>
          )}
        </div>
      </section>
    );
  };

  return (
    <main className="min-h-screen bg-gray-50 px-4 py-8 dark:bg-gray-950 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-6xl">
        <header className="mb-8 flex flex-col gap-4 border-b border-gray-200 pb-6 dark:border-gray-800 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <div className="flex items-center gap-2">
              <span className="relative flex h-2.5 w-2.5">
                <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-red-400 opacity-75" />
                <span className="relative inline-flex h-2.5 w-2.5 rounded-full bg-red-500" />
              </span>
              <p className="text-xs font-bold uppercase tracking-[0.2em] text-red-600 dark:text-red-400">
                {snapshot.status === "COMPLETED" ? "Player Distribution Complete" : "Live Player Distribution"}
              </p>
            </div>
            <h1 className="mt-2 text-2xl font-bold text-gray-900 dark:text-white sm:text-3xl">
              {snapshot.seriesName || "Player Draft"}
            </h1>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              {snapshot.status === "COMPLETED" ? "Final distribution · Read-only view" : "Live spectator view · Updated automatically"}
            </p>
          </div>
          <div className="rounded-xl border border-gray-200 bg-white px-4 py-3 dark:border-gray-800 dark:bg-gray-900">
            <p className="text-xs text-gray-400">Next pick</p>
            <p className="mt-1 text-sm font-semibold text-gray-800 dark:text-white">
              {snapshot.status === "COMPLETED"
                ? "Distribution completed"
                : "Team " + (snapshot.nextPickSide || snapshot.firstPickSide) +
                  " · " + (snapshot.nextPickSide === "A"
                    ? snapshot.teamAName
                    : snapshot.teamBName)}
            </p>
          </div>
        </header>

        <div className="mb-6 grid grid-cols-1 gap-4 lg:grid-cols-2">
          {renderTeam("A")}
          {renderTeam("B")}
        </div>

        <section className={cardClass}>
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="text-base font-semibold text-gray-900 dark:text-white">
                Pick history
              </h2>
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                Picks are shown in the order selected by the organizer.
              </p>
            </div>
            <p className="text-xs font-medium text-gray-500 dark:text-gray-400">
              {snapshot.picks.length} picks · A/B alternating
            </p>
          </div>
          {snapshot.picks.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-gray-200 px-4 py-8 text-center text-sm text-gray-400 dark:border-gray-800">
              Player picks will appear here as the draft progresses.
            </div>
          ) : (
            <ol className="mt-4 divide-y divide-gray-100 dark:divide-gray-800">
              {snapshot.picks.map((pick) => (
                <li key={pick.pickNumber} className="flex items-center gap-3 py-3">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gray-100 text-xs font-bold text-gray-700 dark:bg-gray-800 dark:text-gray-200">
                    {pick.pickNumber}
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-semibold text-gray-800 dark:text-white">
                      {pick.playerName}
                    </p>
                    <p className="text-xs text-gray-500 dark:text-gray-400">
                      {pick.category} · Team {pick.side}
                    </p>
                  </div>
                  <span className="text-xs font-semibold text-gray-500 dark:text-gray-400">
                    #{pick.jerseyNumber}
                  </span>
                </li>
              ))}
            </ol>
          )}
        </section>

        <footer className="mt-6 flex flex-col gap-1 text-center text-xs text-gray-400">
          <span>Last update: {new Date(snapshot.updatedAt).toLocaleTimeString()}</span>
          <span>Powered by CricketLocal</span>
        </footer>
      </div>
    </main>
  );
}
