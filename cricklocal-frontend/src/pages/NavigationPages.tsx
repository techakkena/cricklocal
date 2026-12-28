import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import { getMatches, getMatchHistory } from "../api/matchesApi";
import { getPlayers } from "../api/playersApi";
import { getTeams } from "../api/teamsApi";
import { getLeaderboards } from "../api/leaderboardsApi";
import { getPlayerMatchHistory } from "../api/playerHistoryApi";
import type {
  LeaderboardEntryResponse,
  LeaderboardResponse,
  MatchResponse,
  PlayerMatchHistoryResponse,
  PlayerResponse,
  TeamResponse,
} from "../api/types";

export type MatchDirectoryMode =
  | "upcoming"
  | "live"
  | "history"
  | "live-scoring"
  | "scorecards";

type MatchDirectoryConfig = {
  title: string;
  description: string;
  emptyMessage: string;
};

const matchDirectoryConfig: Record<MatchDirectoryMode, MatchDirectoryConfig> = {
  upcoming: {
    title: "Upcoming Matches",
    description: "Scheduled matches that are ready for preparation.",
    emptyMessage: "There are no upcoming matches at the moment.",
  },
  live: {
    title: "Live Matches",
    description: "Matches currently in progress.",
    emptyMessage: "There are no live matches at the moment.",
  },
  history: {
    title: "Match History",
    description: "Completed and abandoned matches available in your workspace.",
    emptyMessage: "No historical matches are available.",
  },
  "live-scoring": {
    title: "Live Scoring",
    description: "Open the live scoring workspace for a match in progress.",
    emptyMessage: "No match is currently live. Start a scheduled match from Match Management when it is ready.",
  },
  scorecards: {
    title: "Scorecards",
    description: "Browse completed match scorecards and results.",
    emptyMessage: "No completed scorecards are available yet.",
  },
};

function formatDate(value: string | null | undefined): string {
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

function matchTeams(match: MatchResponse): string {
  if (!match.teams?.length) return "Teams not assigned";
  return match.teams.map((team) => team.teamName).join(" vs ");
}

function visibleMatches(matches: MatchResponse[], mode: MatchDirectoryMode): MatchResponse[] {
  switch (mode) {
    case "upcoming":
      return matches.filter((match) => match.status === "SCHEDULED");
    case "live":
    case "live-scoring":
      return matches.filter((match) => match.status === "LIVE");
    case "scorecards":
      return matches.filter((match) => match.status === "COMPLETED");
    case "history":
      return matches;
    default:
      return matches;
  }
}

function matchAction(match: MatchResponse, mode: MatchDirectoryMode): { path: string; label: string } {
  if (mode === "scorecards" || match.status === "COMPLETED" || match.status === "ABANDONED") {
    return { path: "/scorecards/" + match.id, label: "View scorecard" };
  }
  if (match.status === "LIVE") {
    return { path: "/score/match/" + match.id, label: "Open live scoring" };
  }
  return { path: "/matches/" + match.id, label: "Manage match" };
}

export function MatchDirectoryPage({ mode }: { mode: MatchDirectoryMode }) {
  const config = matchDirectoryConfig[mode];
  const [matches, setMatches] = useState<MatchResponse[]>([]);
  const [search, setSearch] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    async function loadMatches() {
      try {
        setLoading(true);
        setError("");
        const response = mode === "history"
          ? await getMatchHistory()
          : await getMatches();
        if (!cancelled) {
          const filtered = visibleMatches(response, mode);
          filtered.sort((a, b) => {
            const first = a.scheduledAt ? new Date(a.scheduledAt).getTime() : 0;
            const second = b.scheduledAt ? new Date(b.scheduledAt).getTime() : 0;
            return mode === "upcoming" ? first - second : second - first;
          });
          setMatches(filtered);
        }
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Unable to load matches.");
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    void loadMatches();
    return () => { cancelled = true; };
  }, [mode]);

  const filteredMatches = useMemo(() => {
    const query = search.trim().toLowerCase();
    if (!query) return matches;
    return matches.filter((match) =>
      [
        match.name,
        match.seriesName ?? "",
        match.venue ?? "",
        matchTeams(match),
      ].join(" ").toLowerCase().includes(query),
    );
  }, [matches, search]);

  return (
    <>
      <PageMeta title={config.title + " | CricketLocal"} description={config.description} />
      <PageBreadcrumb pageTitle={config.title} />
      <div className="space-y-5">
        <div className="flex flex-col gap-3 rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03] sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-lg font-semibold text-gray-800 dark:text-white/90">{config.title}</h2>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{config.description}</p>
          </div>
          <div className="flex gap-2">
            <input
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search matches..."
              className="h-10 min-w-0 rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white sm:w-64"
            />
            <button
              type="button"
              onClick={() => setSearch("")}
              className="rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-600 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.04]"
            >
              Clear
            </button>
          </div>
        </div>

        {loading && (
          <div className="rounded-xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03]">
            Loading matches...
          </div>
        )}
        {!loading && error && (
          <div role="alert" className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">
            {error}
          </div>
        )}
        {!loading && !error && filteredMatches.length === 0 && (
          <div className="rounded-xl border border-dashed border-gray-300 bg-white p-10 text-center dark:border-gray-700 dark:bg-white/[0.03]">
            <h3 className="font-semibold text-gray-800 dark:text-white/90">{config.emptyMessage}</h3>
            {search && <p className="mt-2 text-sm text-gray-500">Try a different search term.</p>}
            <Link to="/matches" className="mt-4 inline-flex rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600">
              Open Match Management
            </Link>
          </div>
        )}
        {!loading && !error && filteredMatches.length > 0 && (
          <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
            <div className="flex items-center justify-between border-b border-gray-200 px-5 py-3 dark:border-gray-800">
              <span className="text-sm font-medium text-gray-700 dark:text-gray-300">Matches</span>
              <span className="text-xs text-gray-500">{filteredMatches.length} found</span>
            </div>
            <div className="divide-y divide-gray-100 dark:divide-gray-800">
              {filteredMatches.map((match) => {
                const action = matchAction(match, mode);
                const statusClass = match.status === "LIVE"
                  ? "bg-green-100 text-green-700"
                  : match.status === "COMPLETED"
                    ? "bg-blue-100 text-blue-700"
                    : match.status === "ABANDONED" || match.status === "CANCELLED"
                      ? "bg-red-100 text-red-700"
                      : "bg-amber-100 text-amber-800";
                return (
                  <div key={match.id} className="flex flex-col gap-3 px-5 py-4 sm:flex-row sm:items-center sm:justify-between">
                    <div className="min-w-0">
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="font-semibold text-gray-800 dark:text-white/90">{match.name}</h3>
                        <span className={"rounded-full px-2.5 py-1 text-xs font-semibold " + statusClass}>{match.status}</span>
                      </div>
                      <p className="mt-1 text-sm text-gray-700 dark:text-gray-300">{matchTeams(match)}</p>
                      <p className="mt-1 text-xs text-gray-500">
                        {formatDate(match.scheduledAt)}
                        {match.venue ? " · " + match.venue : ""}
                        {match.seriesName ? " · " + match.seriesName : " · Standalone match"}
                      </p>
                    </div>
                    <div className="flex shrink-0 flex-wrap gap-2">
                      <Link
                        to={"/matches/" + match.id}
                        className="rounded-lg border border-gray-300 px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.04]"
                      >
                        Details
                      </Link>
                      <Link
                        to={action.path}
                        className="rounded-lg bg-brand-500 px-3 py-2 text-sm font-semibold text-white hover:bg-brand-600"
                      >
                        {action.label}
                      </Link>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}
      </div>
    </>
  );
}

type LeaderboardKind = "batting" | "bowling" | "fielding";
const leaderboardLabels: Record<LeaderboardKind, { title: string; description: string; metric: string }> = {
  batting: {
    title: "Batting Statistics",
    description: "Players ranked by total runs in completed matches.",
    metric: "Runs",
  },
  bowling: {
    title: "Bowling Statistics",
    description: "Players ranked by wickets in completed matches.",
    metric: "Wickets",
  },
  fielding: {
    title: "Fielding Statistics",
    description: "Players ranked by fielding dismissals in completed matches.",
    metric: "Dismissals",
  },
};

function LeaderboardTable({ data, kind }: { data: LeaderboardResponse; kind: LeaderboardKind }) {
  const metric = leaderboardLabels[kind].metric;
  if (!data.entries?.length) {
    return <div className="rounded-xl border border-dashed border-gray-300 p-8 text-center text-sm text-gray-500 dark:border-gray-700">No completed-match statistics are available yet.</div>;
  }
  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-800">
      <table className="min-w-full divide-y divide-gray-200 dark:divide-gray-800">
        <thead className="bg-gray-50 dark:bg-white/[0.03]">
          <tr>
            <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Rank</th>
            <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Player</th>
            <th className="px-4 py-3 text-right text-xs font-semibold uppercase text-gray-500">{metric}</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
          {data.entries.map((entry: LeaderboardEntryResponse) => (
            <tr key={entry.playerId}>
              <td className="px-4 py-3 text-sm font-semibold text-gray-500">{entry.rank}</td>
              <td className="px-4 py-3 text-sm font-medium text-gray-800 dark:text-white/90">{entry.playerName}</td>
              <td className="px-4 py-3 text-right text-sm font-bold text-brand-600 dark:text-brand-400">{entry.primaryValue.toLocaleString("en-IN")}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function LeaderboardPage({ kind }: { kind: LeaderboardKind | "all" }) {
  const [data, setData] = useState<Partial<Record<LeaderboardKind, LeaderboardResponse>>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        setLoading(true);
        setError("");
        const kinds: LeaderboardKind[] = kind === "all" ? ["batting", "bowling", "fielding"] : [kind];
        const responses = await Promise.all(kinds.map(async (item) => ({
          kind: item,
          response: await getLeaderboards(item),
        })));
        if (!cancelled) {
          const next: Partial<Record<LeaderboardKind, LeaderboardResponse>> = {};
          responses.forEach((item) => { next[item.kind] = item.response; });
          setData(next);
        }
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Unable to load statistics.");
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    void load();
    return () => { cancelled = true; };
  }, [kind]);

  const title = kind === "all" ? "Leaderboards" : leaderboardLabels[kind].title;
  const description = kind === "all"
    ? "Performance leaders across batting, bowling and fielding in completed matches."
    : leaderboardLabels[kind].description;
  const kinds: LeaderboardKind[] = kind === "all" ? ["batting", "bowling", "fielding"] : [kind];

  return (
    <>
      <PageMeta title={title + " | CricketLocal"} description={description} />
      <PageBreadcrumb pageTitle={title} />
      <div className="space-y-5">
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <h2 className="text-lg font-semibold text-gray-800 dark:text-white/90">{title}</h2>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{description}</p>
        </div>
        {loading && <div className="rounded-xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03]">Loading statistics...</div>}
        {!loading && error && <div role="alert" className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">{error}</div>}
        {!loading && !error && kinds.map((item) => (
          <section key={item} className="space-y-3 rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="font-semibold text-gray-800 dark:text-white/90">{leaderboardLabels[item].title}</h3>
                <p className="mt-1 text-xs text-gray-500">{leaderboardLabels[item].description}</p>
              </div>
              {kind === "all" && (
                <Link to={"/statistics/" + item} className="text-sm font-medium text-brand-600 hover:text-brand-700 dark:text-brand-400">
                  View details
                </Link>
              )}
            </div>
            {data[item] && <LeaderboardTable data={data[item]} kind={item} />}
          </section>
        ))}
      </div>
    </>
  );
}

export function PlayerHistoryPage() {
  const [players, setPlayers] = useState<PlayerResponse[]>([]);
  const [selectedPlayerId, setSelectedPlayerId] = useState("");
  const [history, setHistory] = useState<PlayerMatchHistoryResponse[]>([]);
  const [loadingPlayers, setLoadingPlayers] = useState(true);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    getPlayers()
      .then((response) => {
        if (!cancelled) {
          setPlayers(response);
          if (response.length > 0) setSelectedPlayerId(String(response[0].id));
        }
      })
      .catch((err) => {
        if (!cancelled) setError(err instanceof Error ? err.message : "Unable to load players.");
      })
      .finally(() => { if (!cancelled) setLoadingPlayers(false); });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    if (!selectedPlayerId) {
      setHistory([]);
      return;
    }
    let cancelled = false;
    async function loadHistory() {
      try {
        setLoadingHistory(true);
        setError("");
        const response = await getPlayerMatchHistory(Number(selectedPlayerId));
        if (!cancelled) setHistory(response);
      } catch (err) {
        if (!cancelled) {
          setHistory([]);
          setError(err instanceof Error ? err.message : "Unable to load player history.");
        }
      } finally {
        if (!cancelled) setLoadingHistory(false);
      }
    }
    void loadHistory();
    return () => { cancelled = true; };
  }, [selectedPlayerId]);

  const selectedPlayer = players.find((player) => String(player.id) === selectedPlayerId);

  return (
    <>
      <PageMeta title="Player History | CricketLocal" description="Review a player's match participation history." />
      <PageBreadcrumb pageTitle="Player History" />
      <div className="space-y-5">
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <h2 className="font-semibold text-gray-800 dark:text-white/90">Select a player</h2>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">View matches in which the selected player appeared in a team lineup.</p>
          <select
            value={selectedPlayerId}
            onChange={(event) => setSelectedPlayerId(event.target.value)}
            disabled={loadingPlayers || players.length === 0}
            className="mt-3 h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white sm:max-w-md"
          >
            {players.length === 0 && <option value="">No players available</option>}
            {players.map((player) => <option key={player.id} value={player.id}>{player.displayName}</option>)}
          </select>
          {selectedPlayer && <p className="mt-3 text-sm font-medium text-brand-600 dark:text-brand-400">{selectedPlayer.displayName} · {history.length} match records</p>}
        </div>
        {loadingPlayers && <p className="text-sm text-gray-500">Loading players...</p>}
        {loadingHistory && <p className="text-sm text-gray-500">Loading match history...</p>}
        {error && <div role="alert" className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">{error}</div>}
        {!loadingPlayers && !loadingHistory && !error && selectedPlayerId && history.length === 0 && (
          <div className="rounded-xl border border-dashed border-gray-300 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-700 dark:bg-white/[0.03]">No match history is available for this player yet.</div>
        )}
        {!loadingHistory && history.length > 0 && (
          <div className="overflow-x-auto rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
            <table className="min-w-full divide-y divide-gray-200 dark:divide-gray-800">
              <thead className="bg-gray-50 dark:bg-white/[0.03]"><tr>
                <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Match</th>
                <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Date</th>
                <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Team</th>
                <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Status</th>
                <th className="px-4 py-3 text-left text-xs font-semibold uppercase text-gray-500">Participation</th>
              </tr></thead>
              <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                {history.map((item) => (
                  <tr key={String(item.matchId) + "-" + String(item.teamId)}>
                    <td className="px-4 py-3 text-sm font-medium text-gray-800 dark:text-white/90">{item.matchName}</td>
                    <td className="px-4 py-3 text-sm text-gray-500">{formatDate(item.matchDate)}</td>
                    <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{item.teamName}</td>
                    <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{item.matchStatus}</td>
                    <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{item.playing ? "Played" : "In squad"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}

export function TeamHistoryPage() {
  const [teams, setTeams] = useState<TeamResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    getTeams()
      .then((response) => { if (!cancelled) setTeams(response); })
      .catch((err) => { if (!cancelled) setError(err instanceof Error ? err.message : "Unable to load team records."); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, []);

  return (
    <>
      <PageMeta title="Team Records | CricketLocal" description="Browse team records and creation details." />
      <PageBreadcrumb pageTitle="Team Records" />
      <div className="space-y-5">
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <h2 className="font-semibold text-gray-800 dark:text-white/90">Team Records</h2>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Team register with city, active status and creation date. Detailed former-roster change history is not currently exposed by the backend.
          </p>
          <Link to="/teams" className="mt-3 inline-flex text-sm font-medium text-brand-600 hover:text-brand-700 dark:text-brand-400">Open Team Management</Link>
        </div>
        {loading && <p className="text-sm text-gray-500">Loading team records...</p>}
        {error && <div role="alert" className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">{error}</div>}
        {!loading && !error && teams.length === 0 && <div className="rounded-xl border border-dashed border-gray-300 p-8 text-center text-sm text-gray-500 dark:border-gray-700">No team records are available.</div>}
        {!loading && !error && teams.length > 0 && (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {teams.map((team) => (
              <article key={team.id} className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h3 className="font-semibold text-gray-800 dark:text-white/90">{team.name}</h3>
                    <p className="mt-1 text-xs font-medium uppercase tracking-wide text-gray-500">{team.shortName}</p>
                  </div>
                  <span className={"rounded-full px-2.5 py-1 text-xs font-semibold " + (team.active ? "bg-green-100 text-green-700" : "bg-gray-100 text-gray-600")}>{team.active ? "ACTIVE" : "INACTIVE"}</span>
                </div>
                <p className="mt-4 text-sm text-gray-600 dark:text-gray-300">{team.city || "City not recorded"}</p>
                <p className="mt-1 text-xs text-gray-500">Created {formatDate(team.createdAt)}</p>
              </article>
            ))}
          </div>
        )}
      </div>
    </>
  );
}
