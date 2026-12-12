import { useEffect, useState } from "react";
import { useParams } from "react-router";
import { getPublicSeriesDetails } from "../api/seriesApi";
import ScorecardDetails from "./ScorecardDetails";
import type {
  SeriesDetailsResponse,
  SeriesMatchResponse,
} from "../api/types";

function formatDate(value: string | null) {
  if (!value) return "Schedule not set";

  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "Schedule not set";

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

function statusStyle(status: string) {
  switch (status) {
    case "LIVE":
      return "bg-green-100 text-green-700";
    case "COMPLETED":
      return "bg-blue-100 text-blue-700";
    case "CANCELLED":
    case "ABANDONED":
      return "bg-red-100 text-red-700";
    default:
      return "bg-yellow-100 text-yellow-700";
  }
}

function MatchCard({
    match,
    displayToken,
  }: {
    match: SeriesMatchResponse;
    displayToken?: string;
  }) {
    const [showScorecard, setShowScorecard] = useState(false);

    const hasScorecard =
      match.status === "COMPLETED" ||
      match.status === "ABANDONED";

    return (
      <div className="space-y-3">
        <div className="flex flex-col gap-3 rounded-xl border border-gray-200 bg-white p-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="min-w-0 flex-1">
            <p className="text-xs text-gray-500">
              Match {match.matchNumber ?? "—"}
            </p>

            <h3 className="mt-1 font-semibold text-gray-800">
              {match.name}
            </h3>

            <div className="mt-2 flex flex-wrap gap-2">
              {match.teams.map((team) => (
                <span
                  key={team.teamId}
                  className="rounded-lg bg-gray-100 px-3 py-1 text-sm text-gray-700"
                >
                  {team.teamName}
                </span>
              ))}

              {match.teams.length === 0 && (
                <span className="text-sm text-gray-500">
                  Teams not assigned
                </span>
              )}
            </div>

            <p className="mt-2 text-xs text-gray-500">
              {formatDate(match.scheduledAt)}
              {match.venue ? ` · ${match.venue}` : ""}
            </p>

            {match.resultText && (
              <p className="mt-2 text-sm font-semibold text-blue-700">
                {match.resultText}
              </p>
            )}
          </div>

          <div className="flex shrink-0 flex-col items-start gap-2 sm:items-end">
            <span
              className={`w-fit rounded-full px-3 py-1 text-xs font-semibold ${statusStyle(match.status)}`}
            >
              {match.status}
            </span>

            {hasScorecard && (
              <button
                type="button"
                onClick={() => setShowScorecard((current) => !current)}
                aria-expanded={showScorecard}
                className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-blue-700"
              >
                {showScorecard ? "Hide Scorecard" : "View Full Scorecard"}
              </button>
            )}
          </div>
        </div>

        {showScorecard && (
          <div className="overflow-hidden rounded-xl border border-gray-200 bg-white p-3 sm:p-5">
            <ScorecardDetails
              matchId={match.id}
              displayToken={displayToken}
              embedded
            />
          </div>
        )}
      </div>
   );
}

export default function PublicSeriesDisplay() {
  const { token } = useParams<{ token: string }>();

  const [details, setDetails] = useState<SeriesDetailsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadPublicSeries() {
      if (!token) {
        setError("Invalid public series link.");
        setLoading(false);
        return;
      }

      try {
        setLoading(true);
        setError("");

        const response = await getPublicSeriesDetails(token);

        if (!cancelled) {
          setDetails(response);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : "This public series link is invalid or has been revoked.",
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    loadPublicSeries();

    return () => {
      cancelled = true;
    };
  }, [token]);

  if (loading) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-gray-50 p-6">
        <p className="text-sm text-gray-500">
          Loading series information...
        </p>
      </main>
    );
  }

  if (error || !details) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-gray-50 p-6">
        <div className="w-full max-w-md rounded-2xl border border-gray-200 bg-white p-8 text-center">
          <h1 className="text-xl font-bold text-gray-800">
            Series Link Unavailable
          </h1>
          <p className="mt-3 text-sm text-red-600">
            {error || "This series could not be found."}
          </p>
          <p className="mt-4 text-xs text-gray-500">
            The link may have been revoked or may be incorrect.
            Please contact the series administrator.
          </p>
        </div>
      </main>
    );
  }

  const {
    series,
    matches,
    standings,
    topBatsmen,
    topBowlers,
    topFielders,
  } = details;

  const completedMatches = matches.filter(
    (match) => match.status === "COMPLETED" || match.status === "ABANDONED",
  ).length;

  const upcomingMatches = matches.filter(
    (match) => match.status === "SCHEDULED",
  ).length;

  const liveMatches = matches.filter(
    (match) => match.status === "LIVE",
  ).length;

  return (
    <main className="min-h-screen bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-6xl space-y-6">
        <header className="rounded-2xl bg-gray-900 px-6 py-5 text-white shadow-sm">
          <p className="text-sm font-semibold tracking-wide text-blue-300">
            CRICKLOCAL
          </p>
          <h1 className="mt-2 text-2xl font-bold">
            {series.name}
          </h1>
          <div className="mt-3 flex flex-wrap items-center gap-3">
            <span
              className={`rounded-full px-3 py-1 text-xs font-semibold ${statusStyle(series.status)}`}
            >
              {series.status}
            </span>
            <span className="text-sm text-gray-300">
              {series.startDate}
              {series.endDate ? ` – ${series.endDate}` : ""}
            </span>
          </div>
          <p className="mt-3 text-xs text-gray-400">
            Public series information
          </p>
        </header>

        <section className="grid grid-cols-2 gap-4 lg:grid-cols-4">
          {[
            ["Total Fixtures", series.totalMatches],
            ["Final Outcomes", completedMatches],
            ["Upcoming", upcomingMatches],
            ["Live Now", liveMatches],
          ].map(([label, value]) => (
            <div
              key={label}
              className="rounded-xl border border-gray-200 bg-white p-5"
            >
              <p className="text-xs text-gray-500">{label}</p>
              <p className="mt-2 text-2xl font-bold text-gray-800">
                {value}
              </p>
            </div>
          ))}
        </section>

        <section className="space-y-3">
          <div>
            <h2 className="text-lg font-bold text-gray-800">
              Fixtures & Results
            </h2>
            <p className="text-sm text-gray-500">
              Match schedule and series results.
            </p>
          </div>

          {matches.length === 0 ? (
            <div className="rounded-xl border border-gray-200 bg-white p-6 text-center text-sm text-gray-500">
              No fixtures are available yet.
            </div>
          ) : (
            matches.map((match) => (
              <MatchCard
                key={match.id}
                match={match}
                displayToken={token}
              />
            ))
          )}
        </section>

        <section className="space-y-4">
          <div>
            <h2 className="text-lg font-bold text-gray-800">
              Series Performance
            </h2>
            <p className="text-sm text-gray-500">
              Top performers from completed matches.
            </p>
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <div className="rounded-xl border border-gray-200 bg-white p-5">
              <h3 className="font-semibold text-gray-800">
                Top 5 Batsmen
              </h3>
              <div className="mt-4 space-y-3">
                {topBatsmen.length === 0 ? (
                  <p className="text-sm text-gray-500">
                    No batting statistics available.
                  </p>
                ) : (
                  topBatsmen.map((player) => (
                    <div
                      key={player.playerId}
                      className="flex justify-between gap-2 border-b border-gray-100 pb-2"
                    >
                      <div>
                        <p className="text-sm font-medium text-gray-800">
                          {player.rank}. {player.playerName}
                        </p>
                        <p className="text-xs text-gray-500">
                          {player.ballsFaced} balls · {player.fours} fours · {player.sixes} sixes
                        </p>
                      </div>
                      <strong className="text-sm text-gray-800">
                        {player.runs}
                      </strong>
                    </div>
                  ))
                )}
              </div>
            </div>

            <div className="rounded-xl border border-gray-200 bg-white p-5">
              <h3 className="font-semibold text-gray-800">
                Top 5 Bowlers
              </h3>
              <div className="mt-4 space-y-3">
                {topBowlers.length === 0 ? (
                  <p className="text-sm text-gray-500">
                    No bowling statistics available.
                  </p>
                ) : (
                  topBowlers.map((player) => {
                    const overs =
                      `${Math.floor(player.ballsBowled / 6)}.${player.ballsBowled % 6}`;

                    return (
                      <div
                        key={player.playerId}
                        className="flex justify-between gap-2 border-b border-gray-100 pb-2"
                      >
                        <div>
                          <p className="text-sm font-medium text-gray-800">
                            {player.rank}. {player.playerName}
                          </p>
                          <p className="text-xs text-gray-500">
                            {overs} overs · {player.runsConceded} runs
                          </p>
                        </div>
                        <strong className="text-sm text-gray-800">
                          {player.wickets} W
                        </strong>
                      </div>
                    );
                  })
                )}
              </div>
            </div>

            <div className="rounded-xl border border-gray-200 bg-white p-5">
              <h3 className="font-semibold text-gray-800">
                Top 5 Fielders
              </h3>
              <div className="mt-4 space-y-3">
                {topFielders.length === 0 ? (
                  <p className="text-sm text-gray-500">
                    No fielding statistics available.
                  </p>
                ) : (
                  topFielders.map((player) => (
                    <div
                      key={player.playerId}
                      className="flex justify-between gap-2 border-b border-gray-100 pb-2"
                    >
                      <div>
                        <p className="text-sm font-medium text-gray-800">
                          {player.rank}. {player.playerName}
                        </p>
                        <p className="text-xs text-gray-500">
                          {player.catches} catches · {player.runOuts} run-outs · {player.stumpings} stumpings
                        </p>
                      </div>
                      <strong className="text-sm text-gray-800">
                        {player.dismissals}
                      </strong>
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        </section>

        <section className="overflow-hidden rounded-xl border border-gray-200 bg-white">
          <div className="border-b border-gray-100 p-5">
            <h2 className="font-bold text-gray-800">
              Points Table
            </h2>
            <p className="mt-1 text-xs text-gray-500">
              Win: 2 points · Abandoned, tied or no-result: 1 point per team
            </p>
          </div>

          {standings.length === 0 ? (
            <p className="p-6 text-center text-sm text-gray-500">
              Points table is not available yet.
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full">
                <thead className="bg-gray-50">
                  <tr>
                    {["Team", "P", "W", "L", "NR", "Pts"].map((heading) => (
                      <th
                        key={heading}
                        className="px-4 py-3 text-left text-xs font-semibold text-gray-500"
                      >
                        {heading}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100">
                  {standings.map((team, index) => (
                    <tr key={team.teamId}>
                      <td className="whitespace-nowrap px-4 py-3 text-sm font-medium text-gray-800">
                        {index + 1}. {team.teamName}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.played}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.won}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.lost}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.noResults}</td>
                      <td className="px-4 py-3 text-sm font-bold text-gray-900">{team.points}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <footer className="py-4 text-center text-xs text-gray-400">
          Powered by CrickLocal
        </footer>
      </div>
    </main>
  );
}