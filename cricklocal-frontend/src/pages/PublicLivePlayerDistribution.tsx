import { useEffect, useState } from "react";
import { useParams } from "react-router";
import {
  getPublicLivePlayerDistribution,
  type PublicLivePlayerDistributionResponse,
} from "../api/playerDistributionApi";

const cardClass =
  "rounded-2xl border border-gray-200 bg-white p-5 shadow-sm dark:border-gray-800 dark:bg-gray-900";

const logoPath = "/images/logo/cricklocal-logo-dark.png";
const supportContact = "techvizag@9391489599";

function PublicPageFooter({ updatedAt }: { updatedAt?: string }) {
  return (
    <footer className="mt-8 border-t border-gray-200 py-5 text-center dark:border-gray-800">
      {updatedAt && (
        <p className="text-xs text-gray-400">
          Last updated: {new Date(updatedAt).toLocaleTimeString()}
        </p>
      )}
      <p className="mt-1 text-sm font-semibold text-gray-600 dark:text-gray-300">
        {supportContact}
      </p>
      <p className="mt-1 text-[11px] text-gray-400">Powered by CricketLocal</p>
    </footer>
  );
}

export default function PublicLivePlayerDistribution() {
  const { token = "" } = useParams<{ token: string }>();
  const [snapshot, setSnapshot] =
    useState<PublicLivePlayerDistributionResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [isRemainingPlayersExpanded, setIsRemainingPlayersExpanded] =
    useState(true);
  const [playerListView, setPlayerListView] = useState<"UNSELECTED" | "ALL">(
    "UNSELECTED",
  );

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
      <main className="flex min-h-screen flex-col items-center justify-center bg-gray-50 px-4 py-8 dark:bg-gray-950">
        <img
          src={logoPath}
          alt="CrickLocal"
          className="mb-6 h-12 w-auto max-w-[200px] object-contain"
        />
        <p className="text-sm text-gray-500 dark:text-gray-400">
          Loading live player distribution...
        </p>
        <div className="mt-auto w-full max-w-6xl">
          <PublicPageFooter />
        </div>
      </main>
    );
  }

  if (error || !snapshot) {
    return (
      <main className="flex min-h-screen flex-col items-center justify-center bg-gray-50 px-4 py-8 dark:bg-gray-950">
        <div className="w-full max-w-md text-center">
          <img
            src={logoPath}
            alt="CrickLocal"
            className="mx-auto mb-6 h-12 w-auto max-w-[200px] object-contain"
          />
          <div className="rounded-2xl border border-gray-200 bg-white p-8 dark:border-gray-800 dark:bg-gray-900">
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
        </div>
        <div className="mt-auto w-full max-w-6xl">
          <PublicPageFooter />
        </div>
      </main>
    );
  }

  const teamAPlayers = snapshot.teamAPlayers ?? [];
  const teamBPlayers = snapshot.teamBPlayers ?? [];
  const selectedPlayerCount = teamAPlayers.length + teamBPlayers.length;
  const remainingPlayers = snapshot.remainingPlayers ?? [];
  const totalPlayerCount = selectedPlayerCount + remainingPlayers.length;
  const allPlayers = [
    ...teamAPlayers.map((player) => ({
      playerName: player.playerName,
      category: player.category,
      jerseyNumber: player.jerseyNumber,
      captain: player.captain,
      assignedTeam: snapshot.teamAName || "Team A",
      isSelected: true,
    })),
    ...teamBPlayers.map((player) => ({
      playerName: player.playerName,
      category: player.category,
      jerseyNumber: player.jerseyNumber,
      captain: player.captain,
      assignedTeam: snapshot.teamBName || "Team B",
      isSelected: true,
    })),
    ...remainingPlayers.map((player) => ({
      playerName: player.playerName,
      category: player.category,
      jerseyNumber: null,
      captain: false,
      assignedTeam: null,
      isSelected: false,
    })),
  ];
  const visiblePlayers =
    playerListView === "ALL"
      ? allPlayers
      : allPlayers.filter((player) => !player.isSelected);

  const renderTeam = (side: "A" | "B") => {
    const teamName = side === "A" ? snapshot.teamAName : snapshot.teamBName;
    const captainName =
      side === "A" ? snapshot.captainAName : snapshot.captainBName;
    const rosterPlayers = side === "A" ? teamAPlayers : teamBPlayers;
    const playerCount = rosterPlayers.length;

    return (
      <section key={side} className={cardClass}>
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <p className="text-xs font-semibold uppercase tracking-wider text-gray-400">
              Team {side}
            </p>
            <h2 className="mt-1 break-words text-xl font-bold text-gray-900 dark:text-white">
              {teamName || "Team not selected"}
            </h2>
            <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
              Captain:{" "}
              <span className="font-medium text-gray-800 dark:text-gray-200">
                {captainName || "To be announced"}
              </span>
            </p>
          </div>
          <div className="shrink-0 rounded-xl bg-brand-50 px-3 py-2 text-center dark:bg-brand-500/10">
            <p className="text-2xl font-bold text-brand-600 dark:text-brand-400">
              {playerCount}
            </p>
            <p className="text-[10px] uppercase tracking-wide text-brand-600 dark:text-brand-400">
              Players
            </p>
          </div>
        </div>

        <div className="mt-4 space-y-2">
          {rosterPlayers.map((player) => (
            <div
              key={`${side}-${player.playerName}-${player.jerseyNumber}`}
              className={
                "flex items-center justify-between gap-3 rounded-lg border px-3 py-2 " +
                (player.captain
                  ? "border-amber-200 bg-amber-50 dark:border-amber-500/30 dark:bg-amber-500/10"
                  : "border-gray-100 dark:border-gray-800")
              }
            >
              <div className="min-w-0">
                <div className="flex flex-wrap items-center gap-2">
                  <p className="truncate text-sm font-semibold text-gray-800 dark:text-gray-100">
                    {player.playerName}
                  </p>
                  {player.captain && (
                    <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold uppercase text-amber-800 dark:bg-amber-500/20 dark:text-amber-200">
                      Captain
                    </span>
                  )}
                </div>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  {player.category}
                </p>
              </div>
              {player.jerseyNumber > 0 ? (
                <span className="shrink-0 rounded-md bg-gray-100 px-2.5 py-1 text-xs font-bold tabular-nums text-gray-600 dark:bg-gray-800 dark:text-gray-300">
                  #{player.jerseyNumber}
                </span>
              ) : (
                <span className="shrink-0 text-[10px] font-medium text-gray-400">
                  Jersey pending
                </span>
              )}
            </div>
          ))}

          {rosterPlayers.length === 0 && (
            <p className="py-6 text-center text-sm text-gray-400">
              No players added to this team yet.
            </p>
          )}
        </div>
      </section>
    );
  };

  return (
    <main className="min-h-screen bg-gray-50 px-4 py-6 dark:bg-gray-950 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-6xl">
        <header className="mb-6 rounded-2xl border border-green-300 bg-gradient-to-r from-green-200 via-emerald-100 to-green-300 px-5 py-5 text-gray-800 shadow-sm sm:px-6">
          <div className="mb-5 flex flex-wrap items-center justify-between gap-4">
            <img
              src={logoPath}
              alt="CrickLocal"
              className="h-12 w-auto max-w-[200px] object-contain"
            />
            <span className="rounded-full bg-white/75 px-3 py-1.5 text-xs font-bold uppercase tracking-wider text-green-900">
              {snapshot.status === "COMPLETED" ? "Distribution Complete" : "Live Distribution"}
            </span>
          </div>

          <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.18em] text-green-800">
                Player Squads
              </p>
              <h1 className="mt-1 text-2xl font-bold text-green-950 sm:text-3xl">
                {snapshot.seriesName || "Player Distribution"}
              </h1>
              <p className="mt-2 max-w-2xl text-sm text-green-900">
                {snapshot.status === "COMPLETED"
                  ? "Final team lists and unpicked players."
                  : "Team lists update automatically as players are selected."}
              </p>
            </div>

            {snapshot.status !== "COMPLETED" && (
              <div className="rounded-xl border border-green-300 bg-white/75 px-4 py-3 sm:min-w-[190px]">
                <p className="text-xs text-green-800">Next selection</p>
                <p className="mt-1 text-sm font-bold text-green-950">
                  Team {snapshot.nextPickSide || snapshot.firstPickSide}
                  {" · "}
                  {snapshot.nextPickSide === "A"
                    ? snapshot.teamAName
                    : snapshot.teamBName}
                </p>
              </div>
            )}
          </div>
        </header>

        <section className="mb-6 grid grid-cols-2 gap-3 sm:grid-cols-4">
          <div className={cardClass}>
            <p className="text-xs font-medium text-gray-500 dark:text-gray-400">
              Total players
            </p>
            <p className="mt-2 text-3xl font-bold text-gray-900 dark:text-white">
              {totalPlayerCount}
            </p>
          </div>
          <div className={cardClass}>
            <p className="text-xs font-medium text-gray-500 dark:text-gray-400">
              Selected
            </p>
            <p className="mt-2 text-3xl font-bold text-green-700 dark:text-green-400">
              {selectedPlayerCount}
            </p>
          </div>
          <div className={cardClass}>
            <p className="text-xs font-medium text-gray-500 dark:text-gray-400">
              Yet to be picked
            </p>
            <p className="mt-2 text-3xl font-bold text-amber-600 dark:text-amber-400">
              {remainingPlayers.length}
            </p>
          </div>
          <div className={cardClass}>
            <p className="text-xs font-medium text-gray-500 dark:text-gray-400">
              Teams
            </p>
            <p className="mt-2 text-3xl font-bold text-gray-900 dark:text-white">
              {snapshot.teamAName && snapshot.teamBName ? 2 : 0}
            </p>
          </div>
        </section>

        <div className="mb-6 grid grid-cols-1 gap-4 lg:grid-cols-2">
          {renderTeam("A")}
          {renderTeam("B")}
        </div>

        <section className={cardClass}>
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="text-lg font-bold text-gray-900 dark:text-white">
                {playerListView === "ALL"
                  ? "All players"
                  : "Players yet to be picked"}
              </h2>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                {playerListView === "ALL"
                  ? "View every player, including their selected team or unpicked status."
                  : "Only players who have not yet been selected for either team."}
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <label
                htmlFor="player-distribution-list-filter"
                className="text-xs font-semibold text-gray-600 dark:text-gray-300"
              >
                Show
              </label>
              <select
                id="player-distribution-list-filter"
                value={playerListView}
                onChange={(event) =>
                  setPlayerListView(event.target.value as "UNSELECTED" | "ALL")
                }
                className="rounded-lg border border-gray-300 bg-white px-3 py-2 text-xs font-semibold text-gray-700 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500/20 dark:border-gray-700 dark:bg-gray-900 dark:text-gray-200"
              >
                <option value="UNSELECTED">Only not yet selected</option>
                <option value="ALL">All players</option>
              </select>
              {visiblePlayers.length > 0 && (
                <button
                  type="button"
                  aria-expanded={isRemainingPlayersExpanded}
                  aria-controls="distribution-players-list"
                  onClick={() =>
                    setIsRemainingPlayersExpanded((expanded) => !expanded)
                  }
                  className="rounded-lg border border-amber-300 bg-white px-3 py-2 text-xs font-semibold text-amber-700 transition hover:bg-amber-50 focus:outline-none focus:ring-2 focus:ring-amber-400 focus:ring-offset-2 dark:border-amber-500/40 dark:bg-gray-900 dark:text-amber-300 dark:hover:bg-amber-500/10 dark:focus:ring-offset-gray-900"
                >
                  {isRemainingPlayersExpanded ? "Close View" : "Open View"}
                </button>
              )}
              <span className="rounded-full bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-700 dark:bg-amber-500/10 dark:text-amber-300">
                {visiblePlayers.length}{" "}
                {playerListView === "ALL" ? "total" : "remaining"}
              </span>
            </div>
          </div>

          {visiblePlayers.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-gray-200 px-4 py-8 text-center dark:border-gray-800">
              <p className="text-sm font-semibold text-gray-700 dark:text-gray-200">
                {playerListView === "ALL"
                  ? "No players are available in this distribution yet."
                  : "All available players have been selected."}
              </p>
            </div>
          ) : isRemainingPlayersExpanded ? (
            <ul
              id="distribution-players-list"
              className="mt-4 grid gap-2 sm:grid-cols-2 lg:grid-cols-3"
            >
              {visiblePlayers.map((player, index) => (
                <li
                  key={`${player.assignedTeam ?? "unassigned"}-${player.playerName}-${player.jerseyNumber ?? "none"}-${index}`}
                  className="flex min-w-0 items-center gap-3 rounded-lg border border-gray-100 px-3 py-3 dark:border-gray-800"
                >
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gray-100 text-xs font-bold text-gray-600 dark:bg-gray-800 dark:text-gray-300">
                    {index + 1}
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="truncate text-sm font-semibold text-gray-800 dark:text-gray-100">
                        {player.playerName}
                      </p>
                      {player.captain && (
                        <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-bold uppercase text-amber-800 dark:bg-amber-500/20 dark:text-amber-200">
                          Captain
                        </span>
                      )}
                    </div>
                    <p className="text-xs text-gray-500 dark:text-gray-400">
                      {player.category}
                    </p>
                  </div>
                  <div className="ml-auto flex shrink-0 flex-col items-end gap-1">
                    <span
                      className={
                        "max-w-[140px] truncate rounded-full px-2 py-1 text-[10px] font-semibold uppercase " +
                        (player.isSelected
                          ? "bg-green-50 text-green-700 dark:bg-green-500/10 dark:text-green-300"
                          : "bg-amber-50 text-amber-700 dark:bg-amber-500/10 dark:text-amber-300")
                      }
                    >
                      {player.assignedTeam || "Not selected"}
                    </span>
                    {player.jerseyNumber !== null && player.jerseyNumber > 0 && (
                      <span className="text-[10px] font-bold tabular-nums text-gray-500 dark:text-gray-400">
                        #{player.jerseyNumber}
                      </span>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          ) : (
            <p
              id="distribution-players-list"
              className="mt-4 rounded-lg bg-gray-50 px-4 py-3 text-sm text-gray-500 dark:bg-gray-800/60 dark:text-gray-400"
            >
              Player list is hidden. Select Open View to display the players.
            </p>
          )}
        </section>

        <PublicPageFooter updatedAt={snapshot.updatedAt} />
      </div>
    </main>
  );
}
