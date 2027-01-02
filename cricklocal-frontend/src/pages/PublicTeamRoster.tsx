import { useEffect, useMemo, useState } from "react";
import { useParams } from "react-router";
import {
  getPublicWorkspaceRoster,
  type PublicWorkspaceRosterResponse,
} from "../api/teamsApi";

export default function PublicTeamRoster() {
  const { token } = useParams<{ token: string }>();
  const [directory, setDirectory] =
    useState<PublicWorkspaceRosterResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadDirectory() {
      if (!token) {
        setError("This public directory link is incomplete.");
        setLoading(false);
        return;
      }

      try {
        setLoading(true);
        setError("");
        const response = await getPublicWorkspaceRoster(token);
        if (!cancelled) {
          setDirectory(response);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : "Unable to load this public team directory.",
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    void loadDirectory();
    return () => {
      cancelled = true;
    };
  }, [token]);

  const filteredTeams = useMemo(() => {
    const teams = directory?.teams ?? [];
    const query = search.trim().toLowerCase();

    if (!query) return teams;

    return teams.reduce<PublicWorkspaceRosterResponse["teams"]>(
      (matchingTeams, team) => {
        const teamMatches =
          team.teamName.toLowerCase().includes(query) ||
          team.shortName.toLowerCase().includes(query) ||
          (team.city ?? "").toLowerCase().includes(query);

        if (teamMatches) {
          matchingTeams.push(team);
          return matchingTeams;
        }

        const matchingPlayers = team.players.filter((player) =>
          player.displayName.toLowerCase().includes(query),
        );

        if (matchingPlayers.length > 0) {
          matchingTeams.push({ ...team, players: matchingPlayers });
        }

        return matchingTeams;
      },
      [],
    );
  }, [directory, search]);

  const totalTeams = directory?.teams.length ?? 0;
  const totalPlayers = (directory?.teams ?? []).reduce(
    (total, team) => total + team.players.length,
    0,
  );

  return (
    <main className="min-h-screen bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-6xl space-y-6">
        <header className="rounded-2xl border border-green-300 bg-gradient-to-r from-green-200 via-emerald-100 to-green-300 px-6 py-5 text-gray-800 shadow-sm">
          <div className="mb-4 flex items-center justify-between gap-4">
            <img
              src="/images/logo/cricklocal-logo-dark.png"
              alt="CrickLocal"
              className="h-12 w-auto max-w-[190px] object-contain"
            />
            <span className="rounded-full bg-white/70 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-green-900">
              Public Directory
            </span>
          </div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-green-800">
            Team & Player Directory
          </p>
          <h1 className="mt-1 text-2xl font-bold text-green-950 sm:text-3xl">
            {directory?.workspaceName ?? "CricketLocal Teams"}
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-green-900">
            Browse active teams and their current squads. This page is read-only
            and is shared by the team administrator.
          </p>
        </header>

        {loading ? (
          <div className="rounded-xl border border-gray-200 bg-white p-10 text-center text-sm text-gray-500 shadow-sm">
            Loading team directory...
          </div>
        ) : error ? (
          <section className="rounded-xl border border-red-200 bg-white p-8 text-center shadow-sm">
            <h2 className="text-lg font-bold text-gray-800">
              Directory unavailable
            </h2>
            <p className="mt-2 text-sm text-red-600">{error}</p>
            <p className="mt-3 text-xs text-gray-500">
              The link may have been revoked or replaced by the workspace
              administrator.
            </p>
          </section>
        ) : directory ? (
          <>
            <section className="grid grid-cols-2 gap-4 sm:grid-cols-3">
              <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
                <p className="text-xs font-medium text-gray-500">Active Teams</p>
                <p className="mt-2 text-3xl font-bold text-gray-900">
                  {totalTeams}
                </p>
              </div>
              <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
                <p className="text-xs font-medium text-gray-500">Active Players</p>
                <p className="mt-2 text-3xl font-bold text-gray-900">
                  {totalPlayers}
                </p>
              </div>
              <div className="col-span-2 rounded-xl border border-gray-200 bg-white p-5 shadow-sm sm:col-span-1">
                <p className="text-xs font-medium text-gray-500">Directory Access</p>
                <p className="mt-2 text-lg font-bold text-green-700">
                  Public · Read only
                </p>
              </div>
            </section>

            <section className="space-y-4">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
                <div>
                  <h2 className="text-xl font-bold text-gray-900">
                    Teams & Squads
                  </h2>
                  <p className="mt-1 text-sm text-gray-500">
                    {filteredTeams.length} team
                    {filteredTeams.length === 1 ? "" : "s"} shown
                  </p>
                </div>
                <div className="w-full sm:max-w-sm">
                  <label
                    htmlFor="public-roster-search"
                    className="mb-1.5 block text-xs font-medium text-gray-600"
                  >
                    Search teams or players
                  </label>
                  <input
                    id="public-roster-search"
                    type="search"
                    value={search}
                    onChange={(event) => setSearch(event.target.value)}
                    placeholder="Enter a team or player name"
                    className="h-11 w-full rounded-lg border border-gray-300 bg-white px-4 text-sm text-gray-800 outline-none transition focus:border-green-500 focus:ring-2 focus:ring-green-500/10"
                  />
                </div>
              </div>

              {filteredTeams.length === 0 ? (
                <div className="rounded-xl border border-gray-200 bg-white p-8 text-center shadow-sm">
                  <p className="font-semibold text-gray-700">
                    {totalTeams === 0
                      ? "No active teams are available."
                      : "No teams or players match your search."}
                  </p>
                  <p className="mt-1 text-sm text-gray-500">
                    {totalTeams === 0
                      ? "Active teams will appear here when they are added to this workspace."
                      : "Try another team or player name."}
                  </p>
                </div>
              ) : (
                <div className="grid gap-4 md:grid-cols-2">
                  {filteredTeams.map((team) => (
                    <article
                      key={team.teamName}
                      className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm"
                    >
                      <div className="border-b border-green-100 bg-gradient-to-r from-green-50 to-emerald-50 px-5 py-4">
                        <div className="flex items-start justify-between gap-3">
                          <div className="min-w-0">
                            <h3 className="truncate text-lg font-bold text-gray-900">
                              {team.teamName}
                            </h3>
                            <p className="mt-1 text-xs font-semibold uppercase tracking-wider text-gray-500">
                              {team.shortName}
                              {team.city ? ` · ${team.city}` : ""}
                            </p>
                          </div>
                          <span className="shrink-0 rounded-full bg-white px-3 py-1 text-xs font-semibold text-green-800 ring-1 ring-green-200">
                            {team.players.length} player
                            {team.players.length === 1 ? "" : "s"}
                          </span>
                        </div>
                      </div>

                      {team.players.length === 0 ? (
                        <p className="px-5 py-5 text-sm text-gray-500">
                          No active players assigned to this team.
                        </p>
                      ) : (
                        <ol className="divide-y divide-gray-100">
                          {team.players.map((player, index) => (
                            <li
                              key={`${team.shortName}-${player.jerseyNumber}-${player.displayName}`}
                              className="flex items-center justify-between gap-3 px-5 py-3"
                            >
                              <div className="flex min-w-0 items-center gap-3">
                                <span className="w-5 shrink-0 text-xs tabular-nums text-gray-400">
                                  {index + 1}.
                                </span>
                                <span className="truncate text-sm font-medium text-gray-800">
                                  {player.displayName}
                                </span>
                                {player.captain && (
                                  <span className="shrink-0 rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-amber-800">
                                    Captain
                                  </span>
                                )}
                              </div>
                              <span className="shrink-0 rounded-md bg-gray-100 px-2.5 py-1 text-xs font-bold tabular-nums text-gray-600">
                                #{player.jerseyNumber}
                              </span>
                            </li>
                          ))}
                        </ol>
                      )}
                    </article>
                  ))}
                </div>
              )}
            </section>

            <footer className="py-3 text-center text-xs text-gray-400">
              Powered by CricketLocal
            </footer>
          </>
        ) : null}
      </div>
    </main>
  );
}
