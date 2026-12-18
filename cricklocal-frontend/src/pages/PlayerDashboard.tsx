import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import PageMeta from "../components/common/PageMeta";
import { usePermissions } from "../context/PermissionContext";
import { getMyCricket } from "../api/playerPortalApi";
import type {
  MatchResponse,
  PlayerPortalResponse,
} from "../api/types";

type PlayerTab = "OVERVIEW" | "PROFILE" | "TEAMS" | "MATCHES" | "SERIES" | "PERFORMANCE";

const TABS: {
  id: PlayerTab;
  label: string;
  moduleKey: string;
}[] = [
  { id: "OVERVIEW", label: "Overview", moduleKey: "DASHBOARD" },
  { id: "PROFILE", label: "My Profile", moduleKey: "DASHBOARD" },
  { id: "TEAMS", label: "My Teams", moduleKey: "TEAMS" },
  { id: "MATCHES", label: "My Matches", moduleKey: "MATCHES" },
  { id: "SERIES", label: "My Series", moduleKey: "SERIES" },
  { id: "PERFORMANCE", label: "My Performance", moduleKey: "HISTORY" },
];

function formatDate(value: string | null | undefined): string {
  if (!value) return "Date not scheduled";
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? "Date not scheduled"
    : date.toLocaleString("en-IN", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "numeric",
        minute: "2-digit",
      });
}

function statusClasses(status: string): string {
  switch (status) {
    case "LIVE":
      return "bg-red-100 text-red-700 dark:bg-red-900/30 dark:text-red-300";
    case "COMPLETED":
      return "bg-green-100 text-green-700 dark:bg-green-900/30 dark:text-green-300";
    case "ABANDONED":
    case "CANCELLED":
      return "bg-gray-100 text-gray-600 dark:bg-gray-800 dark:text-gray-300";
    default:
      return "bg-blue-100 text-blue-700 dark:bg-blue-900/30 dark:text-blue-300";
  }
}

function MatchCard({
  match,
  canViewScorecard,
}: {
  match: MatchResponse;
  canViewScorecard: boolean;
}) {
  const teamNames = match.teams?.map((team) => team.teamName).join(" vs ") ||
    "Teams to be confirmed";
  const hasScorecard =
    canViewScorecard &&
    (match.status === "LIVE" ||
      match.status === "COMPLETED" ||
      match.status === "ABANDONED");

  return (
    <article className="rounded-xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03]">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-sm font-semibold text-gray-900 dark:text-white">
            {match.name}
          </p>
          <p className="mt-1 text-sm text-gray-600 dark:text-gray-300">
            {teamNames}
          </p>
          <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
            {formatDate(match.scheduledAt)}
            {match.venue ? " · " + match.venue : ""}
          </p>
          {match.seriesName && (
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              {match.seriesName}
            </p>
          )}
        </div>
        <span className={"rounded-full px-2.5 py-1 text-xs font-semibold " + statusClasses(match.status)}>
          {match.status.replace(/_/g, " ")}
        </span>
      </div>
      {hasScorecard && (
        <div className="mt-3">
          <Link
            to={`/scorecards/${match.id}`}
            className="inline-flex rounded-lg bg-brand-500 px-3 py-2 text-xs font-semibold text-white hover:bg-brand-600"
          >
            View Scorecard
          </Link>
        </div>
      )}
    </article>
  );
}

function Metric({
  label,
  value,
  note,
}: {
  label: string;
  value: string | number;
  note?: string;
}) {
  return (
    <div className="rounded-xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03]">
      <p className="text-xs font-medium text-gray-500 dark:text-gray-400">{label}</p>
      <p className="mt-2 text-2xl font-bold text-gray-900 dark:text-white">{value}</p>
      {note && <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">{note}</p>}
    </div>
  );
}

function SectionTitle({
  title,
  description,
}: {
  title: string;
  description?: string;
}) {
  return (
    <div>
      <h2 className="text-base font-semibold text-gray-900 dark:text-white">{title}</h2>
      {description && (
        <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{description}</p>
      )}
    </div>
  );
}

export default function PlayerDashboard() {
  const { hasPermission } = usePermissions();
  const canViewTeams = hasPermission("TEAMS", "VIEW");
  const canViewMatches = hasPermission("MATCHES", "VIEW");
  const canViewSeries = hasPermission("SERIES", "VIEW");
  const canViewPerformance = hasPermission("HISTORY", "VIEW");
  const canViewScorecard = hasPermission("SCORECARDS", "VIEW");
  const visibleTabs = TABS.filter((tab) =>
    hasPermission(tab.moduleKey, "VIEW"),
  );

  const [data, setData] = useState<PlayerPortalResponse | null>(null);
  const [activeTab, setActiveTab] = useState<PlayerTab>("OVERVIEW");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadPlayerWorkspace() {
      try {
        setLoading(true);
        setError("");
        const response = await getMyCricket();
        if (!cancelled) setData(response);
      } catch (err) {
        console.error("Failed to load player workspace", err);
        if (!cancelled) {
          setError(
            "Your login is not linked to an approved player profile yet. Please contact your team administrator to link your account to your player record.",
          );
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void loadPlayerWorkspace();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!visibleTabs.some((tab) => tab.id === activeTab)) {
      setActiveTab("OVERVIEW");
    }
  }, [activeTab, visibleTabs]);

  const upcomingMatches = useMemo(
    () => (data?.matches ?? []).filter((match) => match.status === "SCHEDULED"),
    [data],
  );
  const liveMatches = useMemo(
    () => (data?.matches ?? []).filter((match) => match.status === "LIVE"),
    [data],
  );
  const recentMatches = useMemo(
    () =>
      (data?.matches ?? [])
        .filter((match) => ["COMPLETED", "ABANDONED", "CANCELLED"].includes(match.status))
        .sort((a, b) => new Date(b.scheduledAt ?? 0).getTime() - new Date(a.scheduledAt ?? 0).getTime())
        .slice(0, 5),
    [data],
  );

  if (loading) {
    return (
      <div className="flex min-h-[50vh] items-center justify-center text-sm text-gray-500 dark:text-gray-400">
        Loading your cricket workspace...
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="space-y-5">
        <PageMeta title="My Cricket | CricketLocal" description="Your player workspace" />
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-6 dark:border-amber-900/40 dark:bg-amber-900/10">
          <h1 className="text-xl font-bold text-gray-900 dark:text-white">
            Player profile not linked
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-gray-700 dark:text-gray-300">
            {error || "Your CricketLocal player profile could not be loaded."}
          </p>
        </div>
      </div>
    );
  }

  const { profile, teams, matches, series, performance, recentPerformances } = data;

  return (
    <>
      <PageMeta title="My Cricket | CricketLocal" description="Your teams, fixtures, series and personal cricket performance" />
      <div className="space-y-6">
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03] sm:p-6">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.18em] text-brand-500">
                Player Workspace
              </p>
              <h1 className="mt-2 text-2xl font-bold text-gray-900 dark:text-white">
                Welcome, {profile.displayName}
              </h1>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Your cricket teams, matches, competitions and personal performance.
              </p>
            </div>
            <div className="rounded-xl bg-gray-50 px-4 py-3 dark:bg-gray-900/60">
              <p className="text-xs text-gray-500 dark:text-gray-400">Player role</p>
              <p className="mt-1 text-sm font-semibold text-gray-900 dark:text-white">
                {profile.role.replace(/_/g, " ")}
              </p>
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                {teams.length} team membership(s)
              </p>
            </div>
          </div>

          <div className="mt-6 flex gap-2 overflow-x-auto border-b border-gray-200 pb-2 dark:border-gray-800">
            {visibleTabs.map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className={
                  "shrink-0 rounded-lg px-3 py-2 text-sm font-semibold transition " +
                  (activeTab === tab.id
                    ? "bg-brand-500 text-white"
                    : "text-gray-600 hover:bg-gray-100 dark:text-gray-300 dark:hover:bg-white/[0.05]")
                }
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        {activeTab === "OVERVIEW" && (
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
              <Metric label="My Matches" value={performance.matchesPlayed} />
              <Metric label="Runs Scored" value={performance.runs} note={`${performance.fours} fours · ${performance.sixes} sixes`} />
              <Metric label="Wickets" value={performance.wickets} note="Career bowling figures" />
              <Metric label="Upcoming Matches" value={upcomingMatches.length} />
            </div>

            {canViewMatches && liveMatches.length > 0 && (
              <section className="space-y-3">
                <SectionTitle title="Live Matches" description="Live fixtures involving your team." />
                <div className="grid gap-3 lg:grid-cols-2">
                  {liveMatches.map((match) => <MatchCard key={match.id} match={match} canViewScorecard={canViewScorecard} />)}
                </div>
              </section>
            )}

            {canViewMatches && <section className="space-y-3">
              <SectionTitle title="Upcoming Matches" description="Your team's upcoming schedule." />
              {upcomingMatches.length === 0 ? (
                <p className="rounded-xl border border-dashed border-gray-300 p-6 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
                  No upcoming matches are scheduled for your teams.
                </p>
              ) : (
                <div className="grid gap-3 lg:grid-cols-2">
                  {upcomingMatches.slice(0, 4).map((match) => <MatchCard key={match.id} match={match} canViewScorecard={canViewScorecard} />)}
                </div>
              )}
            </section>}

            {canViewTeams && <section className="space-y-3">
              <SectionTitle title="My Teams" description="Your active team memberships." />
              {teams.length === 0 ? (
                <p className="rounded-xl border border-dashed border-gray-300 p-6 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
                  You are not currently assigned to an active team.
                </p>
              ) : (
                <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
                  {teams.map((team) => (
                    <div key={team.teamId} className="rounded-xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03]">
                      <p className="font-semibold text-gray-900 dark:text-white">{team.teamName}</p>
                      <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                        {team.shortName} · Jersey #{team.jerseyNumber ?? "—"}
                      </p>
                      {team.captain && <span className="mt-2 inline-block rounded-full bg-amber-100 px-2 py-1 text-[10px] font-semibold text-amber-700 dark:bg-amber-900/30 dark:text-amber-300">Captain</span>}
                    </div>
                  ))}
                </div>
              )}
            </section>}

            {canViewPerformance && <section className="space-y-3">
              <SectionTitle title="Recent Match Performance" description="Your own batting, bowling and fielding records." />
              <PerformanceTable rows={recentPerformances} />
            </section>}

            {canViewSeries && <section className="space-y-3">
              <SectionTitle title="My Series" description="Competitions involving your teams." />
              {series.length === 0 ? (
                <p className="rounded-xl border border-dashed border-gray-300 p-6 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
                  Your teams are not currently assigned to a series.
                </p>
              ) : (
                <div className="grid gap-3 md:grid-cols-2">
                  {series.slice(0, 4).map((item) => (
                    <Link key={item.id} to={`/series/${item.id}`} className="rounded-xl border border-gray-200 bg-white p-4 transition hover:border-brand-300 dark:border-gray-800 dark:bg-white/[0.03]">
                      <div className="flex items-center justify-between gap-2">
                        <p className="font-semibold text-gray-900 dark:text-white">{item.name}</p>
                        <span className={"rounded-full px-2 py-1 text-[10px] font-semibold " + statusClasses(item.status)}>{item.status}</span>
                      </div>
                      <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">{item.teams.map((team) => team.shortName).join(" · ")}</p>
                    </Link>
                  ))}
                </div>
              )}
            </section>}

            {canViewMatches && recentMatches.length > 0 && (
              <section className="space-y-3">
                <SectionTitle title="Recent Results" description="Completed and abandoned matches involving your team." />
                <div className="grid gap-3 lg:grid-cols-2">
                  {recentMatches.slice(0, 4).map((match) => <MatchCard key={match.id} match={match} canViewScorecard={canViewScorecard} />)}
                </div>
              </section>
            )}
          </div>
        )}

        {activeTab === "PROFILE" && (
          <section className="space-y-4">
            <SectionTitle
              title="My Player Profile"
              description="Your registered CricketLocal player identity and cricket details."
            />
            <div className="grid gap-3 md:grid-cols-2">
              <div className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                <p className="text-xs text-gray-500 dark:text-gray-400">Player name</p>
                <p className="mt-1 text-lg font-semibold text-gray-900 dark:text-white">{profile.displayName}</p>
                <p className="mt-4 text-xs text-gray-500 dark:text-gray-400">Phone</p>
                <p className="mt-1 text-sm font-medium text-gray-900 dark:text-white">{profile.phone || "Not provided"}</p>
                <p className="mt-4 text-xs text-gray-500 dark:text-gray-400">Player category</p>
                <p className="mt-1 text-sm font-medium text-gray-900 dark:text-white">{profile.role.replace(/_/g, " ")}</p>
              </div>
              <div className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                <p className="text-xs text-gray-500 dark:text-gray-400">Batting style</p>
                <p className="mt-1 text-sm font-medium text-gray-900 dark:text-white">{profile.battingStyle?.replace(/_/g, " ") ?? "Not specified"}</p>
                <p className="mt-4 text-xs text-gray-500 dark:text-gray-400">Bowling style</p>
                <p className="mt-1 text-sm font-medium text-gray-900 dark:text-white">{profile.bowlingStyle?.replace(/_/g, " ") ?? "Not specified"}</p>
                <p className="mt-4 text-xs text-gray-500 dark:text-gray-400">Active team memberships</p>
                <p className="mt-1 text-sm font-medium text-gray-900 dark:text-white">{teams.length}</p>
              </div>
            </div>
            <div className="rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-800 dark:border-blue-900/40 dark:bg-blue-900/10 dark:text-blue-300">
              Need to correct your player details? Please contact your team administrator so your official player record can be updated.
            </div>
          </section>
        )}

        {activeTab === "TEAMS" && canViewTeams && (
          <section className="space-y-4">
            <SectionTitle title="My Teams" description="Squads and teammates in teams where you have an active membership." />
            {teams.length === 0 ? (
              <EmptyState text="No active team membership is linked to your player profile." />
            ) : (
              teams.map((team) => (
                <div key={team.teamId} className="overflow-hidden rounded-xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
                  <div className="flex flex-wrap items-center justify-between gap-3 border-b border-gray-200 p-4 dark:border-gray-800">
                    <div>
                      <h2 className="font-semibold text-gray-900 dark:text-white">{team.teamName}</h2>
                      <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">{team.shortName}{team.city ? " · " + team.city : ""} · Your jersey #{team.jerseyNumber ?? "—"}</p>
                    </div>
                    {team.captain && <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-700 dark:bg-amber-900/30 dark:text-amber-300">You are captain</span>}
                  </div>
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[440px] text-left text-sm">
                      <thead className="bg-gray-50 text-xs uppercase text-gray-500 dark:bg-gray-900/60 dark:text-gray-400">
                        <tr><th className="px-4 py-3">Player</th><th className="px-4 py-3">Jersey</th><th className="px-4 py-3">Role</th><th className="px-4 py-3">Team duty</th></tr>
                      </thead>
                      <tbody>
                        {team.roster.map((member) => (
                          <tr key={member.playerId} className="border-t border-gray-100 dark:border-gray-800">
                            <td className="px-4 py-3 font-medium text-gray-900 dark:text-white">{member.playerName}{member.playerId === profile.id ? " (You)" : ""}</td>
                            <td className="px-4 py-3 text-gray-600 dark:text-gray-300">#{member.jerseyNumber ?? "—"}</td>
                            <td className="px-4 py-3 text-gray-600 dark:text-gray-300">{member.playerRole?.replace(/_/g, " ") ?? "—"}</td>
                            <td className="px-4 py-3 text-gray-600 dark:text-gray-300">{member.captain ? "Captain" : "Player"}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              ))
            )}
          </section>
        )}

        {activeTab === "MATCHES" && canViewMatches && (
          <section className="space-y-4">
            <SectionTitle title="My Matches" description="Fixtures involving your current teams and matches where you appeared in the lineup." />
            {matches.length === 0 ? (
              <EmptyState text="No team fixtures or personal match history are linked to your account yet." />
            ) : (
              <div className="grid gap-3 lg:grid-cols-2">
                {matches.map((match) => <MatchCard key={match.id} match={match} canViewScorecard={canViewScorecard} />)}
              </div>
            )}
          </section>
        )}

        {activeTab === "SERIES" && canViewSeries && (
          <section className="space-y-4">
            <SectionTitle title="My Series" description="Competitions containing one of your teams or your direct player participation." />
            {series.length === 0 ? (
              <EmptyState text="No series are linked to your teams yet." />
            ) : (
              <div className="grid gap-3 lg:grid-cols-2">
                {series.map((item) => (
                  <Link key={item.id} to={`/series/${item.id}`} className="rounded-xl border border-gray-200 bg-white p-5 transition hover:border-brand-300 dark:border-gray-800 dark:bg-white/[0.03]">
                    <div className="flex items-center justify-between gap-3">
                      <h2 className="font-semibold text-gray-900 dark:text-white">{item.name}</h2>
                      <span className={"rounded-full px-2 py-1 text-xs font-semibold " + statusClasses(item.status)}>{item.status}</span>
                    </div>
                    <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">{item.startDate}{item.endDate ? " – " + item.endDate : ""}</p>
                    <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">{item.teams.map((team) => team.teamName).join(" · ")}</p>
                    <p className="mt-2 text-xs font-semibold text-brand-600 dark:text-brand-400">View fixtures and standings →</p>
                  </Link>
                ))}
              </div>
            )}
          </section>
        )}

        {activeTab === "PERFORMANCE" && canViewPerformance && (
          <section className="space-y-5">
            <SectionTitle title="My Performance" description="Career figures recorded for your player profile." />
            <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
              <Metric label="Matches" value={performance.matchesPlayed} />
              <Metric label="Runs" value={performance.runs} />
              <Metric label="Balls Faced" value={performance.ballsFaced} />
              <Metric label="Batting Strike Rate" value={performance.ballsFaced > 0 ? ((performance.runs / performance.ballsFaced) * 100).toFixed(1) : "0.0"} />
              <Metric label="Fours" value={performance.fours} />
              <Metric label="Sixes" value={performance.sixes} />
              <Metric label="Wickets" value={performance.wickets} />
              <Metric label="Bowling Overs" value={`${Math.floor(performance.ballsBowled / 6)}.${performance.ballsBowled % 6}`} />
              <Metric label="Runs Conceded" value={performance.runsConceded} />
              <Metric label="Catches" value={performance.catches} />
              <Metric label="Run Outs" value={performance.runOuts} />
              <Metric label="Stumpings" value={performance.stumpings} />
            </div>
            <SectionTitle title="Match-by-Match Performance" />
            <PerformanceTable rows={recentPerformances} />
          </section>
        )}
      </div>
    </>
  );
}

function EmptyState({ text }: { text: string }) {
  return (
    <div className="rounded-xl border border-dashed border-gray-300 p-8 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
      {text}
    </div>
  );
}

function PerformanceTable({
  rows,
}: {
  rows: PlayerPortalResponse["recentPerformances"];
}) {
  if (rows.length === 0) {
    return <EmptyState text="Your performance records will appear here after you play matches." />;
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
      <table className="w-full min-w-[680px] text-left text-sm">
        <thead className="bg-gray-50 text-xs uppercase text-gray-500 dark:bg-gray-900/60 dark:text-gray-400">
          <tr>
            <th className="px-4 py-3">Match</th>
            <th className="px-4 py-3 text-right">Runs (Balls)</th>
            <th className="px-4 py-3 text-right">4s / 6s</th>
            <th className="px-4 py-3 text-right">Wickets</th>
            <th className="px-4 py-3 text-right">Bowling</th>
            <th className="px-4 py-3 text-right">Fielding</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.matchId} className="border-t border-gray-100 dark:border-gray-800">
              <td className="px-4 py-3">
                <p className="font-medium text-gray-900 dark:text-white">{row.matchName}</p>
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">{formatDate(row.matchDate)}</p>
              </td>
              <td className="px-4 py-3 text-right font-semibold text-gray-900 dark:text-white">{row.runs} ({row.ballsFaced})</td>
              <td className="px-4 py-3 text-right text-gray-600 dark:text-gray-300">{row.fours} / {row.sixes}</td>
              <td className="px-4 py-3 text-right text-gray-600 dark:text-gray-300">{row.wickets}</td>
              <td className="px-4 py-3 text-right text-gray-600 dark:text-gray-300">{Math.floor(row.ballsBowled / 6)}.{row.ballsBowled % 6} - {row.runsConceded}</td>
              <td className="px-4 py-3 text-right text-gray-600 dark:text-gray-300">{row.catches} C · {row.runOuts} RO · {row.stumpings} ST</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
