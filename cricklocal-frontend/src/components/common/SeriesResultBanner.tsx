import type { SeriesStandingResponse, SeriesStatus } from "../../api/types";

interface SeriesResultBannerProps {
  status: SeriesStatus;
  standings: SeriesStandingResponse[] | null | undefined;
}

export default function SeriesResultBanner({
  status,
  standings,
}: SeriesResultBannerProps) {
  if (status !== "COMPLETED") {
    return null;
  }

  const rows = standings ?? [];
  const leader = rows[0];
  const tiedLeaders = leader
    ? rows.filter(
        (standing) =>
          standing.points === leader.points && standing.won === leader.won,
      )
    : [];

  const winner =
    leader && leader.won > 0 && tiedLeaders.length === 1 ? leader : null;
  const isTied = Boolean(leader && leader.won > 0 && tiedLeaders.length > 1);

  return (
    <section
      aria-label="Series result"
      className="rounded-2xl border border-amber-300 bg-gradient-to-r from-amber-100 via-yellow-50 to-amber-100 px-5 py-5 shadow-sm dark:border-amber-500/30 dark:from-amber-500/10 dark:via-yellow-500/5 dark:to-amber-500/10"
    >
      <div className="flex items-center gap-4">
        <div
          aria-hidden="true"
          className="flex h-14 w-14 shrink-0 items-center justify-center rounded-full bg-white/80 text-3xl shadow-sm dark:bg-amber-400/10"
        >
          🏆
        </div>

        <div className="min-w-0">
          <p className="text-xs font-bold uppercase tracking-[0.2em] text-amber-800 dark:text-amber-300">
            {winner ? "Series Champions" : "Final Series Result"}
          </p>

          {winner ? (
            <>
              <h2 className="mt-1 text-2xl font-extrabold text-amber-950 dark:text-amber-200">
                {winner.teamName}
              </h2>
              <p className="mt-1 text-sm font-medium text-amber-900 dark:text-amber-300">
                {winner.won} {winner.won === 1 ? "win" : "wins"} · {winner.points} points
              </p>
            </>
          ) : isTied ? (
            <>
              <h2 className="mt-1 text-2xl font-extrabold text-amber-950 dark:text-amber-200">
                Series Tied
              </h2>
              <p className="mt-1 text-sm font-semibold text-amber-900 dark:text-amber-300">
                {tiedLeaders.map((team) => team.teamName).join(" · ")}
              </p>
              <p className="mt-1 text-xs text-amber-800 dark:text-amber-400">
                The leading teams finished level on points and wins.
              </p>
            </>
          ) : (
            <>
              <h2 className="mt-1 text-2xl font-extrabold text-amber-950 dark:text-amber-200">
                No Winner Declared
              </h2>
              <p className="mt-1 text-sm text-amber-900 dark:text-amber-300">
                The series is complete, but no team recorded a match win.
              </p>
            </>
          )}
        </div>
      </div>
    </section>
  );
}
