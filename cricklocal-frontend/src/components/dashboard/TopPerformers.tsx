import { Link } from "react-router";
import { useEffect, useState } from "react";
import { apiGet } from "../../api/apiClient";

interface LeaderboardEntry {
  rank: number;
  playerId: number;
  playerName: string;
  primaryValue: number;
  secondaryValue: number;
}

interface LeaderboardResponse {
  category: string;
  entries: LeaderboardEntry[];
}

type Performer = {
  playerId: number;
  name: string;
  value: string;
  rank: number;
};

function PerformerList({
  title,
  items,
  emptyMessage,
}: {
  title: string;
  items: Performer[];
  emptyMessage: string;
}) {
  return (
    <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
      <div className="mb-5 flex items-center justify-between">
        <div>
          <h3 className="text-lg font-semibold text-gray-800 dark:text-white/90">
            {title}
          </h3>
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Current tournament leaders
          </p>
        </div>

        <Link
          to="/players"
          className="text-sm font-medium text-brand-500 hover:text-brand-600"
        >
          View Players
        </Link>
      </div>

      {items.length === 0 ? (
        <p className="py-6 text-center text-sm text-gray-500 dark:text-gray-400">
          {emptyMessage}
        </p>
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <Link
              key={`${item.rank}-${item.playerId}`}
              to={`/players?playerId=${item.playerId}`}
              className="flex items-center justify-between rounded-lg p-3 transition hover:bg-gray-50 dark:hover:bg-white/[0.05]"
            >
              <div className="flex items-center gap-3">
                <span className="flex h-8 w-8 items-center justify-center rounded-full bg-gray-100 text-sm font-semibold text-gray-700 dark:bg-gray-800 dark:text-gray-300">
                  {item.rank}
                </span>

                <span className="text-sm font-medium text-gray-800 dark:text-white/90">
                  {item.name}
                </span>
              </div>

              <span className="text-sm font-semibold text-gray-600 dark:text-gray-300">
                {item.value}
              </span>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}

export default function TopPerformers() {
  const [topBatters, setTopBatters] = useState<Performer[]>([]);
  const [topBowlers, setTopBowlers] = useState<Performer[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadTopPerformers() {
      try {
        setLoading(true);
        setError("");

        const [runs, wickets] = await Promise.all([
          apiGet<LeaderboardResponse>("/api/leaderboards/top-runs"),
          apiGet<LeaderboardResponse>("/api/leaderboards/top-wickets"),
        ]);

        if (cancelled) {
          return;
        }

        setTopBatters(
          runs.entries.slice(0, 5).map((entry) => ({
            playerId: entry.playerId,
            name: entry.playerName,
            value: `${entry.primaryValue} runs`,
            rank: entry.rank,
          }))
        );

        setTopBowlers(
          wickets.entries.slice(0, 5).map((entry) => ({
            playerId: entry.playerId,
            name: entry.playerName,
            value: `${entry.primaryValue} wickets`,
            rank: entry.rank,
          }))
        );
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : "Unable to load top performers.",
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    loadTopPerformers();

    return () => {
      cancelled = true;
    };
  }, []);

  if (loading) {
    return (
      <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Loading top batters...
          </p>
        </div>

        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <p className="text-sm text-gray-500 dark:text-gray-400">
            Loading top bowlers...
          </p>
        </div>
      </div>
    );
  }
  if (error) {
    return (
      <div className="rounded-2xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
        {error}
      </div>
    );
  }
  return (
    <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
      <PerformerList
        title="Top Batters"
        items={topBatters}
        emptyMessage="No batting statistics available yet."
      />

      <PerformerList
        title="Top Bowlers"
        items={topBowlers}
        emptyMessage="No bowling statistics available yet."
      />
    </div>
  );
}