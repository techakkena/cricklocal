import { useEffect, useMemo, useState } from "react";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import PrintReportButton from "../components/common/PrintReportButton";
import { getDetailedLeaderboardStatistics } from "../api/detailedStatisticsApi";
import { getSeries } from "../api/seriesApi";
import { usePermissions } from "../context/PermissionContext";
import type {
  DetailedLeaderboardEntryResponse,
  DetailedLeaderboardResponse,
  SeriesResponse,
} from "../api/types";

type StatisticsKind = "all" | "batting" | "bowling" | "fielding";
type CategoryKind = Exclude<StatisticsKind, "all">;

const categories: CategoryKind[] = ["batting", "bowling", "fielding"];

const pageConfig: Record<StatisticsKind, { title: string; description: string }> = {
  all: {
    title: "Leaderboards",
    description: "All completed-match performances, with filters for series, performance type and player.",
  },
  batting: {
    title: "Batting Statistics",
    description: "Detailed batting records including run distribution, average and strike rate.",
  },
  bowling: {
    title: "Bowling Statistics",
    description: "Detailed bowling records including economy, wickets and dismissal types.",
  },
  fielding: {
    title: "Fielding Statistics",
    description: "Fielding dismissals broken down by catches, run outs, stumpings and other types.",
  },
};

function numberValue(value: number | null | undefined): number {
  return Number.isFinite(value) ? Number(value) : 0;
}

function formatRate(value: number, hasValue: boolean): string {
  return hasValue ? numberValue(value).toFixed(2) : "—";
}

function formatOvers(ballsBowled: number): string {
  const balls = numberValue(ballsBowled);
  return `${Math.floor(balls / 6)}.${balls % 6}`;
}

function titleCase(value: string): string {
  return value
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}

function dismissalSummary(counts: Record<string, number> | null | undefined): string {
  const items = Object.entries(counts ?? {})
    .filter(([, count]) => numberValue(count) > 0)
    .sort(([first], [second]) => first.localeCompare(second))
    .map(([type, count]) => `${titleCase(type)} ${count}`);
  return items.length > 0 ? items.join(" · ") : "—";
}

function tableClass(): string {
  return "min-w-full divide-y divide-gray-200 text-xs dark:divide-gray-800";
}

function headerClass(align: "left" | "right" = "left"): string {
  const alignment = align === "right" ? "text-right" : "text-left";
  return `whitespace-nowrap bg-gray-50 px-3 py-3 ${alignment} text-[11px] font-semibold uppercase tracking-wide text-gray-500 dark:bg-white/[0.03] dark:text-gray-400`;
}

function cellClass(align: "left" | "right" = "left"): string {
  const alignment = align === "right" ? "text-right" : "text-left";
  return `whitespace-nowrap px-3 py-3 ${alignment} text-gray-700 dark:text-gray-300`;
}

function guideScore(entry: DetailedLeaderboardEntryResponse): number {
  // Keep this formula aligned with PlayerAwardService.AwardTotals.toResponse().
  const score =
    entry.batting.runs
    + entry.bowling.wickets * 20
    + entry.bowling.maidens * 8
    + entry.fielding.catches * 8
    + entry.fielding.runOuts * 10
    + entry.fielding.stumpings * 10
    - entry.bowling.runsConceded * 0.25;
  return Math.round(score * 100) / 100;
}

function sortedBatters(entries: DetailedLeaderboardEntryResponse[]) {
  return entries
    .filter((entry) => entry.batting.innings > 0)
    .sort((a, b) =>
      b.batting.runs - a.batting.runs
      || b.batting.average - a.batting.average
      || b.batting.strikeRate - a.batting.strikeRate
      || a.playerName.localeCompare(b.playerName),
    )
    .map((entry, index) => ({ entry, rank: index + 1 }));
}

function sortedBowlers(entries: DetailedLeaderboardEntryResponse[]) {
  return entries
    .filter((entry) => entry.bowling.innings > 0)
    .sort((a, b) =>
      b.bowling.wickets - a.bowling.wickets
      || a.bowling.economy - b.bowling.economy
      || a.bowling.runsConceded - b.bowling.runsConceded
      || a.playerName.localeCompare(b.playerName),
    )
    .map((entry, index) => ({ entry, rank: index + 1 }));
}

function sortedFielders(entries: DetailedLeaderboardEntryResponse[]) {
  return entries
    .filter((entry) => entry.fielding.dismissals > 0)
    .sort((a, b) =>
      b.fielding.dismissals - a.fielding.dismissals
      || b.fielding.catches - a.fielding.catches
      || a.playerName.localeCompare(b.playerName),
    )
    .map((entry, index) => ({ entry, rank: index + 1 }));
}

function CombinedLeaderboardTable({ entries }: { entries: DetailedLeaderboardEntryResponse[] }) {
  const rows = [...entries].sort((a, b) =>
    guideScore(b) - guideScore(a)
    || b.batting.runs - a.batting.runs
    || b.bowling.wickets - a.bowling.wickets
    || b.fielding.dismissals - a.fielding.dismissals
    || a.playerName.localeCompare(b.playerName),
  );

  if (rows.length === 0) {
    return <EmptyStatistics message="No completed-match performances are available yet." />;
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-800">
      <table className={tableClass()}>
        <thead>
          <tr>
            <th className={headerClass()}>Rank</th>
            <th className={headerClass()}>Player</th>
            <th className={headerClass("right")}>Runs</th>
            <th className={headerClass("right")}>Bat SR</th>
            <th className={headerClass("right")}>Wickets</th>
            <th className={headerClass("right")}>Economy</th>
            <th className={headerClass("right")}>Fielding dismissals</th>
            <th className={headerClass("right")}>Catches</th>
            <th className={headerClass("right")}>Run outs</th>
            <th className={headerClass("right")}>Stumpings</th>
            <th className={headerClass("right")}>Guide score</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
          {rows.map((entry, index) => (
            <tr key={entry.playerId}>
              <td className={cellClass()}>{index + 1}</td>
              <td className={cellClass()}>
                <span className="font-semibold text-gray-900 dark:text-white/90">
                  {entry.playerName}
                </span>
              </td>
              <td className={cellClass("right")}>{entry.batting.runs}</td>
              <td className={cellClass("right")}>
                {formatRate(entry.batting.strikeRate, entry.batting.ballsFaced > 0)}
              </td>
              <td className={cellClass("right")}>{entry.bowling.wickets}</td>
              <td className={cellClass("right")}>
                {formatRate(entry.bowling.economy, entry.bowling.ballsBowled > 0)}
              </td>
              <td className={cellClass("right")}>{entry.fielding.dismissals}</td>
              <td className={cellClass("right")}>{entry.fielding.catches}</td>
              <td className={cellClass("right")}>{entry.fielding.runOuts}</td>
              <td className={cellClass("right")}>{entry.fielding.stumpings}</td>
              <td className={cellClass("right")}>
                <span className="font-bold text-brand-600 dark:text-brand-400">
                  {guideScore(entry).toFixed(2)}
                </span>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function BattingTable({ entries }: { entries: DetailedLeaderboardEntryResponse[] }) {
  const rows = sortedBatters(entries);
  if (rows.length === 0) {
    return <EmptyStatistics message="No batting records are available for this selection." />;
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-800">
      <table className={tableClass()}>
        <thead>
          <tr>
            <th className={headerClass()}>Rank</th>
            <th className={headerClass()}>Player</th>
            <th className={headerClass("right")}>Mat</th>
            <th className={headerClass("right")}>Inn</th>
            <th className={headerClass("right")}>Runs</th>
            <th className={headerClass("right")}>Balls</th>
            <th className={headerClass("right")}>1s</th>
            <th className={headerClass("right")}>2s</th>
            <th className={headerClass("right")}>3s</th>
            <th className={headerClass("right")}>4s</th>
            <th className={headerClass("right")}>6s</th>
            <th className={headerClass("right")}>Dots</th>
            <th className={headerClass("right")}>Out</th>
            <th className={headerClass("right")}>Not out</th>
            <th className={headerClass("right")}>Average</th>
            <th className={headerClass("right")}>Strike rate</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
          {rows.map(({ entry, rank }) => (
            <tr key={entry.playerId}>
              <td className={cellClass()}>{rank}</td>
              <td className={cellClass()}><span className="font-semibold text-gray-900 dark:text-white/90">{entry.playerName}</span></td>
              <td className={cellClass("right")}>{entry.batting.matchesPlayed}</td>
              <td className={cellClass("right")}>{entry.batting.innings}</td>
              <td className={cellClass("right")}><span className="font-bold text-brand-600 dark:text-brand-400">{entry.batting.runs}</span></td>
              <td className={cellClass("right")}>{entry.batting.ballsFaced}</td>
              <td className={cellClass("right")}>{entry.batting.singles}</td>
              <td className={cellClass("right")}>{entry.batting.doubles}</td>
              <td className={cellClass("right")}>{entry.batting.triples}</td>
              <td className={cellClass("right")}>{entry.batting.fours}</td>
              <td className={cellClass("right")}>{entry.batting.sixes}</td>
              <td className={cellClass("right")}>{entry.batting.dotBalls}</td>
              <td className={cellClass("right")}>{entry.batting.dismissals}</td>
              <td className={cellClass("right")}>{entry.batting.notOuts}</td>
              <td className={cellClass("right")}>{formatRate(entry.batting.average, entry.batting.dismissals > 0)}</td>
              <td className={cellClass("right")}><span className="font-semibold">{formatRate(entry.batting.strikeRate, entry.batting.ballsFaced > 0)}</span></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function BowlingTable({ entries }: { entries: DetailedLeaderboardEntryResponse[] }) {
  const rows = sortedBowlers(entries);
  if (rows.length === 0) {
    return <EmptyStatistics message="No bowling records are available for this selection." />;
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-800">
      <table className={tableClass()}>
        <thead>
          <tr>
            <th className={headerClass()}>Rank</th>
            <th className={headerClass()}>Player</th>
            <th className={headerClass("right")}>Mat</th>
            <th className={headerClass("right")}>Inn</th>
            <th className={headerClass("right")}>Overs</th>
            <th className={headerClass("right")}>Runs</th>
            <th className={headerClass("right")}>Wkts</th>
            <th className={headerClass("right")}>Maidens</th>
            <th className={headerClass("right")}>Economy</th>
            <th className={headerClass("right")}>Average</th>
            <th className={headerClass("right")}>Strike rate</th>
            <th className={headerClass("right")}>4s conceded</th>
            <th className={headerClass("right")}>6s conceded</th>
            <th className={headerClass("right")}>Wides</th>
            <th className={headerClass("right")}>No-balls</th>
            <th className={headerClass()}>Dismissal types</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
          {rows.map(({ entry, rank }) => (
            <tr key={entry.playerId}>
              <td className={cellClass()}>{rank}</td>
              <td className={cellClass()}><span className="font-semibold text-gray-900 dark:text-white/90">{entry.playerName}</span></td>
              <td className={cellClass("right")}>{entry.bowling.matchesPlayed}</td>
              <td className={cellClass("right")}>{entry.bowling.innings}</td>
              <td className={cellClass("right")}>{formatOvers(entry.bowling.ballsBowled)}</td>
              <td className={cellClass("right")}>{entry.bowling.runsConceded}</td>
              <td className={cellClass("right")}><span className="font-bold text-brand-600 dark:text-brand-400">{entry.bowling.wickets}</span></td>
              <td className={cellClass("right")}>{entry.bowling.maidens}</td>
              <td className={cellClass("right")}><span className="font-semibold">{formatRate(entry.bowling.economy, entry.bowling.ballsBowled > 0)}</span></td>
              <td className={cellClass("right")}>{formatRate(entry.bowling.average, entry.bowling.wickets > 0)}</td>
              <td className={cellClass("right")}>{formatRate(entry.bowling.strikeRate, entry.bowling.wickets > 0)}</td>
              <td className={cellClass("right")}>{entry.bowling.foursConceded}</td>
              <td className={cellClass("right")}>{entry.bowling.sixesConceded}</td>
              <td className={cellClass("right")}>{entry.bowling.wides}</td>
              <td className={cellClass("right")}>{entry.bowling.noBalls}</td>
              <td className="min-w-64 px-3 py-3 text-xs text-gray-600 dark:text-gray-300">{dismissalSummary(entry.bowling.dismissalTypes)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function FieldingTable({ entries }: { entries: DetailedLeaderboardEntryResponse[] }) {
  const rows = sortedFielders(entries);
  if (rows.length === 0) {
    return <EmptyStatistics message="No fielding records are available for this selection." />;
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 dark:border-gray-800">
      <table className={tableClass()}>
        <thead>
          <tr>
            <th className={headerClass()}>Rank</th>
            <th className={headerClass()}>Player</th>
            <th className={headerClass("right")}>Mat</th>
            <th className={headerClass("right")}>Dismissals</th>
            <th className={headerClass("right")}>Catches</th>
            <th className={headerClass("right")}>Run outs</th>
            <th className={headerClass("right")}>Stumpings</th>
            <th className={headerClass("right")}>Other</th>
            <th className={headerClass()}>Dismissal types</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
          {rows.map(({ entry, rank }) => (
            <tr key={entry.playerId}>
              <td className={cellClass()}>{rank}</td>
              <td className={cellClass()}><span className="font-semibold text-gray-900 dark:text-white/90">{entry.playerName}</span></td>
              <td className={cellClass("right")}>{entry.fielding.matchesPlayed}</td>
              <td className={cellClass("right")}><span className="font-bold text-brand-600 dark:text-brand-400">{entry.fielding.dismissals}</span></td>
              <td className={cellClass("right")}>{entry.fielding.catches}</td>
              <td className={cellClass("right")}>{entry.fielding.runOuts}</td>
              <td className={cellClass("right")}>{entry.fielding.stumpings}</td>
              <td className={cellClass("right")}>{entry.fielding.otherDismissals}</td>
              <td className="min-w-64 px-3 py-3 text-xs text-gray-600 dark:text-gray-300">{dismissalSummary(entry.fielding.dismissalTypes)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function EmptyStatistics({ message }: { message: string }) {
  return (
    <div className="rounded-xl border border-dashed border-gray-300 px-5 py-9 text-center text-sm text-gray-500 dark:border-gray-700 dark:text-gray-400">
      {message}
    </div>
  );
}

function StatisticsSection({
  category,
  entries,
}: {
  category: CategoryKind;
  entries: DetailedLeaderboardEntryResponse[];
}) {
  const config = {
    batting: {
      title: "Batting performances",
      description: "Run scoring, shot distribution, average and strike rate.",
    },
    bowling: {
      title: "Bowling performances",
      description: "Overs, wickets, economy, averages and credited dismissal types.",
    },
    fielding: {
      title: "Fielding performances",
      description: "Fielding dismissals and the types of dismissal recorded for each player.",
    },
  }[category];

  return (
    <section className="space-y-3 rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
      <div>
        <h3 className="font-semibold text-gray-800 dark:text-white/90">{config.title}</h3>
        <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">{config.description}</p>
      </div>
      {category === "batting" && <BattingTable entries={entries} />}
      {category === "bowling" && <BowlingTable entries={entries} />}
      {category === "fielding" && <FieldingTable entries={entries} />}
    </section>
  );
}

export default function DetailedStatisticsPage({ kind }: { kind: StatisticsKind }) {
  const { hasPermission, loading: permissionsLoading } = usePermissions();
  const canViewSeries = hasPermission("SERIES", "VIEW");

  const [response, setResponse] = useState<DetailedLeaderboardResponse | null>(null);
  const [selectedKind, setSelectedKind] = useState<StatisticsKind>("all");
  const [selectedPlayerId, setSelectedPlayerId] = useState("all");
  const [selectedSeriesId, setSelectedSeriesId] = useState("all");
  const [seriesOptions, setSeriesOptions] = useState<SeriesResponse[]>([]);
  const [seriesOptionsLoaded, setSeriesOptionsLoaded] = useState(false);
  const [seriesOptionsError, setSeriesOptionsError] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const config = pageConfig[kind];

  useEffect(() => {
    let cancelled = false;

    async function loadSeriesOptions() {
      if (permissionsLoading) return;

      if (!canViewSeries) {
        setSeriesOptions([]);
        setSeriesOptionsLoaded(true);
        return;
      }

      try {
        setSeriesOptionsError("");
        const result = await getSeries();
        if (!cancelled) setSeriesOptions(result);
      } catch (err) {
        if (!cancelled) {
          setSeriesOptionsError(
            err instanceof Error ? err.message : "Unable to load series filters.",
          );
        }
      } finally {
        if (!cancelled) setSeriesOptionsLoaded(true);
      }
    }

    void loadSeriesOptions();
    return () => { cancelled = true; };
  }, [permissionsLoading, canViewSeries]);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        setLoading(true);
        setError("");
        const requestedSeriesId = selectedSeriesId === "all"
          ? undefined
          : Number(selectedSeriesId);
        const result = await getDetailedLeaderboardStatistics(requestedSeriesId);
        if (!cancelled) setResponse(result);
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Unable to load detailed statistics.");
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void load();
    return () => { cancelled = true; };
  }, [selectedSeriesId]);

  const entries = response?.entries ?? [];
  const playerOptions = useMemo(
    () => [...entries].sort((a, b) =>
      guideScore(b) - guideScore(a)
      || b.batting.runs - a.batting.runs
      || b.bowling.wickets - a.bowling.wickets
      || a.playerName.localeCompare(b.playerName),
    ),
    [entries],
  );
  const filteredEntries = useMemo(
    () => selectedPlayerId === "all"
      ? entries
      : entries.filter((entry) => String(entry.playerId) === selectedPlayerId),
    [entries, selectedPlayerId],
  );

  const visibleCategories: CategoryKind[] = kind !== "all"
    ? [kind]
    : selectedKind === "all"
      ? categories
      : [selectedKind];

  return (
    <>
      <PageMeta title={config.title + " | CricketLocal"} description={config.description} />
      <div className="cricklocal-print-root space-y-5">
        <div className="cricklocal-no-print">
          <PageBreadcrumb pageTitle={config.title} />
        </div>
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <h2 className="text-lg font-semibold text-gray-800 dark:text-white/90">{config.title}</h2>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{config.description}</p>
            </div>
            <PrintReportButton disabled={loading || Boolean(error) || !response} />
          </div>
          <div className="cricklocal-no-print mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {kind === "all" && (
              <label className="block">
                <span className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-gray-500">Performance type</span>
                <select
                  value={selectedKind}
                  onChange={(event) => setSelectedKind(event.target.value as StatisticsKind)}
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white"
                >
                  <option value="all">All performances</option>
                  <option value="batting">Batting</option>
                  <option value="bowling">Bowling</option>
                  <option value="fielding">Fielding</option>
                </select>
              </label>
            )}
            {canViewSeries && seriesOptionsLoaded && seriesOptions.length > 0 && (
              <label className="block">
                <span className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-gray-500">Series</span>
                <select
                  value={selectedSeriesId}
                  onChange={(event) => {
                    setSelectedSeriesId(event.target.value);
                    setSelectedPlayerId("all");
                  }}
                  disabled={loading}
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-500 disabled:opacity-60 dark:border-gray-700 dark:text-white"
                >
                  <option value="all">All series & standalone matches</option>
                  {seriesOptions.map((series) => (
                    <option key={series.id} value={series.id}>
                      {series.name} ({titleCase(series.status)})
                    </option>
                  ))}
                </select>
              </label>
            )}
            <label className="block">
              <span className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-gray-500">Player</span>
              <select
                value={selectedPlayerId}
                onChange={(event) => setSelectedPlayerId(event.target.value)}
                disabled={loading || playerOptions.length === 0}
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-500 disabled:opacity-60 dark:border-gray-700 dark:text-white"
              >
                <option value="all">All players</option>
                {playerOptions.map((player) => (
                  <option key={player.playerId} value={player.playerId}>
                    {player.playerName} — Guide {guideScore(player).toFixed(2)}
                  </option>
                ))}
              </select>
            </label>
          </div>
          {seriesOptionsError && canViewSeries && (
            <p className="mt-2 text-xs text-amber-600 dark:text-amber-400">
              Series filter unavailable: {seriesOptionsError}
            </p>
          )}
          {response && (
            <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">
              {filteredEntries.length} player{filteredEntries.length === 1 ? "" : "s"} in the selected view · {selectedSeriesId === "all" ? "All series and standalone matches" : seriesOptions.find((series) => String(series.id) === selectedSeriesId)?.name ?? "Selected series"} · Completed matches only
            </p>
          )}
          <p className="cricklocal-print-only mt-3 text-xs text-gray-500">
            Category: {kind === "all" ? titleCase(selectedKind) : titleCase(kind)} · Series: {selectedSeriesId === "all" ? "All series and standalone matches" : seriesOptions.find((series) => String(series.id) === selectedSeriesId)?.name ?? "Selected series"} · Player: {selectedPlayerId === "all" ? "All players" : playerOptions.find((player) => String(player.playerId) === selectedPlayerId)?.playerName ?? "Selected player"} · Completed matches only
          </p>
        </div>

        {loading && (
          <div className="rounded-xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03]">
            Loading detailed statistics...
          </div>
        )}
        {!loading && error && (
          <div role="alert" className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">
            {error}
          </div>
        )}
        {!loading && !error && kind === "all" && selectedKind === "all" && (
          <section className="space-y-3 rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
            <div>
              <h3 className="font-semibold text-gray-800 dark:text-white/90">All player performances</h3>
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                Batting, bowling and fielding figures together · ordered by Guide Score
              </p>
            </div>
            <CombinedLeaderboardTable entries={filteredEntries} />
          </section>
        )}
        {!loading && !error && visibleCategories.length > 0
          && !(kind === "all" && selectedKind === "all")
          && visibleCategories.map((category) => (
            <StatisticsSection key={category} category={category} entries={filteredEntries} />
          ))}
      </div>
    </>
  );
}
