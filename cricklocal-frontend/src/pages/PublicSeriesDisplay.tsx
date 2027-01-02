import { API_BASE_URL } from "../api/apiClient";
import { useEffect, useState } from "react";
import { useParams } from "react-router";
import SeriesResultBanner from "../components/common/SeriesResultBanner";
import {
  getPublicSeriesDetails,
  getPublicTeamSquad,
  getPublicSeriesPlayerDraft,
} from "../api/seriesApi";

import type {
  PublicTeamSquadPlayerResponse,
  SeriesPlayerDraftResponse,
} from "../api/seriesApi";
import ScorecardDetails from "./ScorecardDetails";
import type {
  PublicSeriesFixtureResponse,
  SeriesDetailsResponse,
  SeriesMatchResponse,
  SeriesTeamResponse,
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
  seriesTeams,
}: {
  match: SeriesMatchResponse;
  displayToken?: string;
  seriesTeams: SeriesTeamResponse[];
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
            Match {match.matchNumber ?? "\u2014"}
          </p>
          <h3 className="mt-1 font-semibold text-gray-800">
            {match.name}
          </h3>
          <div className="mt-3 grid gap-2 sm:grid-cols-2">
            {match.teams.map((team) => {
              const captainName = seriesTeams.find(
                (seriesTeam) => seriesTeam.teamId === team.teamId,
              )?.captainName;

              return (
                <div
                  key={team.teamId}
                  className="rounded-lg bg-gray-100 px-3 py-2"
                >
                  <p className="text-sm font-semibold text-gray-800">
                    {team.teamName}
                  </p>
                  <p className="mt-1 text-xs text-gray-600">
                    Captain: {captainName || "Not assigned"}
                  </p>
                </div>
               );
            })}
            {match.teams.length === 0 && (
              <span className="text-sm text-gray-500">
                Teams not assigned
              </span>
            )}
          </div>

          <p className="mt-2 text-xs text-gray-500">
            {formatDate(match.scheduledAt)}
            {match.venue ? ` \u00B7 ${match.venue}` : ""}
          </p>

          {match.resultText && (
            <p className="mt-2 text-sm font-semibold text-blue-700">
              {match.resultText}
            </p>
          )}
          {match.manOfTheMatch && (
            <div className="mt-3 flex items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3">
              {match.manOfTheMatch.photoUrl && (
                <img
                  src={`${API_BASE_URL}${match.manOfTheMatch.photoUrl}`}
                  alt={match.manOfTheMatch.playerName}
                  className="h-14 w-14 shrink-0 rounded-full border-2 border-amber-300 bg-white object-cover"
                  onError={(event) => event.currentTarget.remove()}
                />
              )}
              <div>
                <p className="text-[10px] font-bold uppercase tracking-wider text-amber-700">Congratulations · Man of the Match</p>
                <p className="text-sm font-bold text-amber-900">{match.manOfTheMatch.playerName}</p>
                {match.manOfTheMatch.reason && (
                  <p className="mt-0.5 text-xs text-amber-800">{match.manOfTheMatch.reason}</p>
                )}
              </div>
            </div>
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

function getFixtureParticipantLabel(
  slot: PublicSeriesFixtureResponse["participants"][number],
): string {
  if (slot.teamName) {
    return slot.teamName;
  }

  switch (slot.type) {
    case "MATCH_WINNER":
      return `Winner of Fixture ${slot.sourceFixtureNumber ?? "TBD"}`;
    case "MATCH_LOSER":
      return `Loser of Fixture ${slot.sourceFixtureNumber ?? "TBD"}`;
    case "DRAW_POOL":
      return "Draw selection pending";
    case "DRAW_TEAM":
    case "TBD":
    default:
      return "To be decided";
  }
}

function PlannedFixtureCard({
  fixture,
  seriesTeams,
}: {
  fixture: PublicSeriesFixtureResponse;
  seriesTeams: SeriesTeamResponse[];
}) {
  const participants = [...fixture.participants].sort((a, b) =>
    a.side.localeCompare(b.side),
  );

  return (
    <div className="rounded-xl border border-blue-200 bg-white p-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0 flex-1">
          <p className="text-xs font-semibold uppercase tracking-wide text-blue-700">
            Fixture {fixture.fixtureNumber} \u00B7 {fixture.stageName}
          </p>
          <h3 className="mt-1 font-semibold text-gray-800">
            {fixture.name}
          </h3>

          <div className="mt-3 grid gap-2 sm:grid-cols-2">
            {participants.map((slot) => {
              const captainName =
                slot.teamId == null
                  ? null
                  : seriesTeams.find(
                      (team) => team.teamId === slot.teamId,
                    )?.captainName;

              return (
                <div
                  key={slot.id}
                  className="rounded-lg bg-gray-100 px-3 py-2"
                >
                  <p className="text-xs text-gray-500">
                    {slot.side === "TEAM_A" ? "Team A" : "Team B"}
                  </p>
                  <p className="mt-1 text-sm font-semibold text-gray-800">
                    {getFixtureParticipantLabel(slot)}
                  </p>
                  <p className="mt-1 text-xs text-gray-600">
                    Captain: {slot.teamName
                      ? captainName || "Not assigned"
                      : "Pending"}
                  </p>
                </div>
              );
            })}
          </div>

          <p className="mt-3 text-xs text-gray-500">
            {formatDate(fixture.scheduledAt)}
            {fixture.venue ? ` \u00B7 ${fixture.venue}` : ""}
          </p>
        </div>

        <span className="w-fit shrink-0 rounded-full bg-yellow-100 px-3 py-1 text-xs font-semibold text-yellow-700">
          SCHEDULED
        </span>
      </div>
    </div>
  );
}
export default function PublicSeriesDisplay() {
  const { token } = useParams<{ token: string }>();

  const [details, setDetails] = useState<SeriesDetailsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedSquadTeamId, setSelectedSquadTeamId] =
    useState<number | null>(null);

  const [squadPlayers, setSquadPlayers] =
    useState<PublicTeamSquadPlayerResponse[]>([]);

  const [squadLoading, setSquadLoading] = useState(false);
  const [squadError, setSquadError] = useState("");
  const [playerDraft, setPlayerDraft] = useState<SeriesPlayerDraftResponse | null>(null);
  const [playerDraftError, setPlayerDraftError] = useState("");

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

  useEffect(() => {
    let cancelled = false;

    if (!token) {
      setPlayerDraft(null);
      return;
    }

    async function refreshPlayerDraft() {
      try {
        const response = await getPublicSeriesPlayerDraft(token!);
        if (!cancelled) {
          setPlayerDraft(response);
          setPlayerDraftError("");
        }
      } catch (err) {
        if (!cancelled) {
          setPlayerDraftError(
            err instanceof Error ? err.message : "Unable to refresh the live player draft.",
          );
        }
      }
    }

    void refreshPlayerDraft();
    const intervalId = window.setInterval(() => {
      void refreshPlayerDraft();
    }, 6000);

    return () => {
      cancelled = true;
      window.clearInterval(intervalId);
    };
  }, [token]);

  useEffect(() => {
    let cancelled = false;

    if (selectedSquadTeamId === null || !token) {
      setSquadPlayers([]);
      setSquadError("");
      setSquadLoading(false);
      return;
    }

    async function loadSquad() {
      try {
        setSquadLoading(true);
        setSquadError("");
        setSquadPlayers([]);

        const response = await getPublicTeamSquad(
          token!,
          selectedSquadTeamId!,
        );

        if (!cancelled) {
          setSquadPlayers(response);
        }
      } catch (err) {
        if (!cancelled) {
          setSquadError(
            err instanceof Error
              ? err.message
              : "Unable to load this team's squad.",
          );
          setSquadPlayers([]);
        }
      } finally {
        if (!cancelled) {
          setSquadLoading(false);
        }
      }
    }

    loadSquad();

    return () => {
      cancelled = true;
    };
  }, [selectedSquadTeamId, token]);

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
    fixtures = [],
  } = details;

  const completedMatches = matches.filter(
    (match) => match.status === "COMPLETED" || match.status === "ABANDONED",
  ).length;

  const scheduledMatches = matches
    .filter((match) => match.status === "SCHEDULED")
    .sort(
      (a, b) =>
        new Date(a.scheduledAt ?? 0).getTime() -
        new Date(b.scheduledAt ?? 0).getTime(),
    );

  // Planned fixtures without an actual Match are shown here until
  // both teams are resolved and the backend creates the Match record.
  const scheduledFixtures = fixtures
    .filter((fixture) => !fixture.matchId && Boolean(fixture.scheduledAt))
    .sort(
      (a, b) =>
        new Date(a.scheduledAt ?? 0).getTime() -
        new Date(b.scheduledAt ?? 0).getTime(),
    );

  const otherMatches = matches.filter(
    (match) => match.status !== "SCHEDULED",
  );

  const upcomingMatches =
    scheduledMatches.length + scheduledFixtures.length;

  const liveMatches = matches.filter(
    (match) => match.status === "LIVE",
  ).length;

  // Prefer the captain snapshot saved with this series draft. A team may be
  // reused in a later series with a different captain.
  const publicSeriesTeams = (series.teams ?? []).map((team) => {
    const savedDraftTeam = playerDraft?.teams.find(
      (draftTeam) => draftTeam.teamId === team.teamId,
    );
    return {
      ...team,
      captainName: savedDraftTeam?.captainName ?? team.captainName,
    };
  });

  return (
    <main className="min-h-screen bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-6xl space-y-6">
       <header className="rounded-2xl border border-green-400 bg-gradient-to-r from-green-200 via-emerald-100 to-green-300 px-6 py-5 text-gray-800 shadow-sm">
        <div className="mb-3 flex items-center justify-between gap-4">
          <img
              src="/images/logo/cricklocal-logo-dark.png"
              alt="CrickLocal"
              className="h-12 w-auto max-w-[190px] object-contain"
            />
            <span className="rounded-full bg-white/70 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-green-900">
              Tournament
            </span>
          </div>
          <h1 className="mt-2 text-2xl font-bold text-green-950">
            {series.name}
          </h1>
          <div className="mt-3 flex flex-wrap items-center gap-3">
            <span
              className={`rounded-full px-3 py-1 text-xs font-semibold ${statusStyle(series.status)}`}
            >
              {series.status}
            </span>
            <span className="text-sm font-medium text-gray-700">
              {series.startDate}
              {series.endDate ? ` – ${series.endDate}` : ""}
            </span>
          </div>
          <p className="mt-3 text-xs text-gray-700">
            Page provided for tournament information
          </p>
        </header>

        <SeriesResultBanner status={series.status} standings={standings} />

        {series.manOfTheSeries && (
          <section className="rounded-2xl border border-amber-300 bg-gradient-to-r from-amber-100 via-yellow-50 to-amber-100 p-5 shadow-sm">
            <p className="text-xs font-bold uppercase tracking-[0.2em] text-amber-800">
              Series Award
            </p>
            <h2 className="mt-1 text-lg font-bold text-amber-950">
              Man of the Series
            </h2>
            <div className="mt-3 flex flex-col items-center gap-3 text-center sm:flex-row sm:text-left">
              {series.manOfTheSeries.photoUrl && (
                <img
                  src={`${API_BASE_URL}${series.manOfTheSeries.photoUrl}`}
                  alt={series.manOfTheSeries.playerName}
                  className="h-28 w-28 rounded-full border-4 border-amber-300 bg-white object-cover shadow-md"
                  onError={(event) => event.currentTarget.remove()}
                />
              )}
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-amber-800">Congratulations!</p>
                <p className="mt-1 text-2xl font-extrabold text-amber-950">
                  {series.manOfTheSeries.playerName}
                </p>
                {series.manOfTheSeries.reason && (
                  <p className="mt-1 text-sm text-amber-900">
                    {series.manOfTheSeries.reason}
                  </p>
                )}
              </div>
            </div>
          </section>
        )}

        {playerDraft?.configured && (
          <section className="space-y-4 rounded-2xl border border-green-200 bg-white p-5 shadow-sm">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-green-700">
                  {playerDraft.finalized ? "Finalized Distribution" : "Live Player Draft"}
                </p>
                <h2 className="mt-1 text-xl font-bold text-gray-900">
                  Team Squads & Player Distribution
                </h2>
                <p className="mt-1 text-sm text-gray-500">
                  Captains are included in the squad. Player roles and remaining availability refresh automatically.
                </p>
              </div>
              <span className={`rounded-full px-3 py-1.5 text-xs font-bold ${playerDraft.finalized ? "bg-blue-100 text-blue-700" : "bg-green-100 text-green-700"}`}>
                {playerDraft.finalized ? "Completed" : "Updating live"}
              </span>
            </div>

            {!playerDraft.finalized && playerDraft.nextPickTeamName && (
              <div className="rounded-xl bg-green-50 px-4 py-3 text-sm text-green-900">
                <strong>Next pick:</strong> {playerDraft.nextPickTeamName}
              </div>
            )}

            <div className="grid gap-4 lg:grid-cols-2">
              {playerDraft.teams.map((team) => (
                <div key={team.teamId} className="rounded-xl border border-gray-200 p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-100 pb-3">
                    <div>
                      <h3 className="font-bold text-gray-900">{team.teamName}</h3>
                      <p className="mt-1 text-xs text-gray-500">Captain: {team.captainName}</p>
                    </div>
                    <span className="rounded-full bg-gray-100 px-3 py-1 text-xs font-semibold text-gray-700">
                      {team.playerCount}/{team.playersPerTeam}
                    </span>
                  </div>
                  <div className="mt-3 space-y-2">
                    {team.players.map((player, index) => (
                      <div key={player.playerId} className="flex items-center justify-between gap-3 rounded-lg bg-gray-50 px-3 py-2">
                        <div className="min-w-0">
                          <p className="truncate text-sm font-semibold text-gray-800">
                            {index + 1}. {player.playerName}
                            {player.captain ? " (Captain)" : ""}
                          </p>
                          <p className="text-xs text-gray-500">{player.category}</p>
                        </div>
                        {player.jerseyNumber != null && (
                          <span className="shrink-0 rounded-md bg-white px-2 py-1 text-xs font-semibold text-gray-600">
                            #{player.jerseyNumber}
                          </span>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className="grid gap-4 lg:grid-cols-2">
              <div className="rounded-xl border border-gray-200 p-4">
                <h3 className="font-semibold text-gray-800">
                  {playerDraft.finalized ? "Players Not Selected" : "Remaining Players"} ({playerDraft.availablePlayers.length})
                </h3>
                {playerDraft.availablePlayers.length === 0 ? (
                  <p className="mt-3 text-sm text-gray-500">No unassigned players remain.</p>
                ) : (
                  <div className="mt-3 grid gap-2 sm:grid-cols-2">
                    {playerDraft.availablePlayers.map((player) => (
                      <div key={player.playerId} className="rounded-lg bg-gray-50 px-3 py-2">
                        <p className="text-sm font-medium text-gray-800">{player.playerName}</p>
                        <p className="text-xs text-gray-500">{player.category}</p>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="rounded-xl border border-gray-200 p-4">
                <h3 className="font-semibold text-gray-800">Pick History ({playerDraft.picks.length})</h3>
                {playerDraft.picks.length === 0 ? (
                  <p className="mt-3 text-sm text-gray-500">No picks have been made yet.</p>
                ) : (
                  <div className="mt-3 max-h-72 space-y-2 overflow-y-auto">
                    {playerDraft.picks.map((pick) => (
                      <div key={pick.pickNumber} className="flex items-center justify-between gap-3 rounded-lg bg-gray-50 px-3 py-2">
                        <div>
                          <p className="text-sm font-semibold text-gray-800">#{pick.pickNumber} {pick.playerName}</p>
                          <p className="text-xs text-gray-500">{pick.teamName} · {pick.category}</p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
            {playerDraftError && (
              <p className="text-xs text-amber-700">{playerDraftError} Live updates may be temporarily delayed.</p>
            )}
          </section>
        )}

        <section aria-labelledby="series-teams-heading" className="space-y-3">
          <div>
            <h2 id="series-teams-heading" className="text-lg font-bold text-gray-800">
              Participating Teams & Captains
            </h2>
            <p className="text-sm text-gray-500">
              Teams and captains saved for this series.
            </p>
          </div>

          {publicSeriesTeams.length > 0 ? (
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {publicSeriesTeams.map((team) => (
                <div
                  key={team.teamId}
                  className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <h3 className="text-base font-semibold text-gray-800">
                        {team.teamName}
                      </h3>
                      <p className="mt-1 text-xs font-medium uppercase tracking-wide text-gray-500">
                        {team.shortName}
                      </p>
                    </div>
                    {team.drawNumber != null && (
                      <span className="shrink-0 rounded-full bg-gray-100 px-2.5 py-1 text-xs font-semibold text-gray-600">
                        Draw {team.drawNumber}
                      </span>
                    )}
                  </div>
                  <div className="mt-3 border-t border-gray-100 pt-3">
                    <p className="text-xs font-medium text-gray-500">
                      Team Captain
                    </p>

                    {team.captainName ? (
                      <span className="mt-2 inline-flex items-center rounded-full border border-green-200 bg-green-100 px-3 py-1.5 text-sm font-bold text-green-800 shadow-sm">
                        {team.captainName}
                      </span>
                    ) : (
                      <p className="mt-1 text-sm text-gray-500">
                        Captain not assigned
                      </p>
                    )}
                  </div>
                  <div className="mt-3">
                    <button
                      type="button"
                      onClick={() =>
                        setSelectedSquadTeamId((current) =>
                          current === team.teamId ? null : team.teamId,
                        )
                      }
                      aria-expanded={selectedSquadTeamId === team.teamId}
                      className="w-full rounded-lg border border-green-200 bg-green-100 px-4 py-2 text-sm font-semibold text-green-800 transition hover:bg-green-200"
                    >
                      {selectedSquadTeamId === team.teamId ? "Hide Squad" : "View Squad"}
                    </button>
                  </div>

                  {selectedSquadTeamId === team.teamId && (
                    <div className="mt-3 rounded-lg border border-gray-200 bg-gray-50 p-3">
                      <h4 className="mb-3 text-sm font-bold text-gray-800">
                        {team.teamName} - Squad
                      </h4>

                      {squadLoading ? (
                        <p className="text-sm text-gray-500">Loading squad...</p>
                      ) : squadError ? (
                        <p className="text-sm text-red-600">{squadError}</p>
                      ) : squadPlayers.length === 0 ? (
                        <p className="text-sm text-gray-500">
                          No active players are currently assigned to this team.
                        </p>
                      ) : (
                        <div className="space-y-2">
                          {squadPlayers.map((player, index) => (
                            <div
                              key={player.playerId}
                              className="flex items-center justify-between gap-3 rounded-md bg-white px-3 py-2"
                            >
                              <div className="flex min-w-0 items-center gap-2">
                                <span className="text-xs text-gray-400">
                                  {index + 1}.
                                </span>
                                <span className="truncate text-sm font-medium text-gray-800">
                                  {player.displayName}
                                </span>
                                {player.captain && (
                                  <span className="shrink-0 rounded-full bg-yellow-100 px-2 py-0.5 text-xs font-semibold text-yellow-800">
                                    Captain
                                  </span>
                                )}
                                <span className="text-xs text-gray-500">
                                  {player.category}
                                </span>
                              </div>

                              {player.jerseyNumber != null && (
                                <span className="shrink-0 rounded-md bg-gray-100 px-2 py-1 text-xs font-semibold text-gray-600">
                                  #{player.jerseyNumber}
                                </span>
                              )}
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <div className="rounded-xl border border-gray-200 bg-white p-5 text-sm text-gray-500">
              No teams have been added to this series yet.
            </div>
          )}
        </section>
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

        <section
          aria-labelledby="points-table-heading"
          className="overflow-hidden rounded-xl border-2 border-green-200 bg-white shadow-sm ring-1 ring-green-100"
        >
          <div className="border-b border-green-100 bg-gradient-to-r from-green-50 via-emerald-50 to-green-100 p-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2
                id="points-table-heading"
                className="font-bold text-green-950"
              >
                Points Table
              </h2>
              <span className="rounded-full border border-green-200 bg-white px-3 py-1 text-[11px] font-semibold uppercase tracking-wide text-green-800">
                Tournament Standings
              </span>
            </div>
            <p className="mt-1 text-xs text-green-800">
              Win: 2 points · Abandoned, tied or no-result: 1 point per team
            </p>
          </div>

          {standings.length === 0 ? (
            <p className="bg-green-50/40 p-6 text-center text-sm text-gray-600">
              Points table is not available yet.
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full">
                <thead className="bg-green-50">
                  <tr>
                    {["Team", "P", "W", "L", "NR", "Pts"].map((heading) => (
                      <th
                        key={heading}
                        className={`px-4 py-3 text-left text-xs font-bold ${heading === "Pts" ? "text-green-800" : "text-gray-600"}`}
                      >
                        {heading}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-green-100">
                  {standings.map((team, index) => (
                    <tr
                      key={team.teamId}
                      className="transition-colors hover:bg-green-50/70"
                    >
                      <td className="whitespace-nowrap px-4 py-3 text-sm font-semibold text-gray-800">
                        {index + 1}. {team.teamName}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.played}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.won}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.lost}</td>
                      <td className="px-4 py-3 text-sm text-gray-600">{team.noResults}</td>
                      <td className="px-4 py-3 text-sm">
                        <span className="inline-flex min-w-10 justify-center rounded-lg bg-green-100 px-3 py-1 font-bold text-green-800">
                          {team.points}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="space-y-3">
          <div>
            <h2 className="text-lg font-bold text-gray-800">
              Upcoming Match Schedule
            </h2>
            <p className="text-sm text-gray-500">
              Upcoming dates, venues, teams and captains.
            </p>
          </div>

          {scheduledMatches.length === 0 && scheduledFixtures.length === 0 ? (
            <div className="rounded-xl border border-gray-200 bg-white p-6 text-center text-sm text-gray-500">
              No upcoming matches have been scheduled yet.
            </div>
          ) : (
            <div className="space-y-3">
              {scheduledMatches.map((match) => (
                <MatchCard
                  key={`match-${match.id}`}
                  match={match}
                  displayToken={token}
                  seriesTeams={publicSeriesTeams}
                />
              ))}

              {scheduledFixtures.map((fixture) => (
                <PlannedFixtureCard
                  key={`fixture-${fixture.id}`}
                  fixture={fixture}
                  seriesTeams={publicSeriesTeams}
                />
              ))}
            </div>
          )}
        </section>

        <section className="space-y-3">
          <div>
            <h2 className="text-lg font-bold text-gray-800">
              Fixtures & Results
            </h2>
            <p className="text-sm text-gray-500">
              Live matches and completed series results.
            </p>
          </div>

          {otherMatches.length === 0 ? (
            <div className="rounded-xl border border-gray-200 bg-white p-6 text-center text-sm text-gray-500">
              No previous or live match results are available yet.
            </div>
          ) : (
            otherMatches.map((match) => (
              <MatchCard
                key={`match-${match.id}`}
                match={match}
                displayToken={token}
                seriesTeams={publicSeriesTeams}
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



        <footer className="py-4 text-center text-xs text-gray-400">
          Developed by techVizag@9391489599
        </footer>
      </div>
    </main>
  );
}