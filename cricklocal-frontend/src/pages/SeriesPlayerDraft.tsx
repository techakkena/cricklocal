import { useEffect, useState, type FormEvent } from "react";
import { Link, useParams } from "react-router";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import {
  configureSeriesPlayerDraft,
  createSeriesPlayerDraftPick,
  finalizeSeriesPlayerDraft,
  getSeriesById,
  getSeriesPlayerDraft,
  undoLastSeriesPlayerDraftPick,
} from "../api/seriesApi";
import type { SeriesPlayerDraftResponse } from "../api/seriesApi";
import type { SeriesResponse } from "../api/types";
import { usePermissions } from "../context/PermissionContext";

function categoryLabel(category: string) {
  return category.replace(/_/g, " ");
}

export default function SeriesPlayerDraft() {
  const { seriesId } = useParams<{ seriesId: string }>();
  const { hasPermission, loading: permissionsLoading } = usePermissions();
  const canViewSeries = hasPermission("SERIES", "VIEW");
  const canEditSeries = hasPermission("SERIES", "EDIT");

  const [series, setSeries] = useState<SeriesResponse | null>(null);
  const [draft, setDraft] = useState<SeriesPlayerDraftResponse | null>(null);
  const [teamAId, setTeamAId] = useState("");
  const [teamBId, setTeamBId] = useState("");
  const [firstPickTeamId, setFirstPickTeamId] = useState("");
  const [playersPerTeam, setPlayersPerTeam] = useState("15");
  const [selectedPlayerId, setSelectedPlayerId] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  async function loadPage() {
    if (!seriesId || !Number.isInteger(Number(seriesId))) {
      setError("Invalid series identifier.");
      setLoading(false);
      return;
    }
    try {
      setError("");
      const [seriesResponse, draftResponse] = await Promise.all([
        getSeriesById(Number(seriesId)),
        getSeriesPlayerDraft(Number(seriesId)),
      ]);
      setSeries(seriesResponse);
      setDraft(draftResponse);
      setTeamAId(String(
        draftResponse.configured
          ? draftResponse.teamAId
          : seriesResponse.teams[0]?.teamId ?? "",
      ));
      setTeamBId(String(
        draftResponse.configured
          ? draftResponse.teamBId
          : seriesResponse.teams[1]?.teamId ?? "",
      ));
      setFirstPickTeamId(String(
        draftResponse.configured
          ? draftResponse.firstPickTeamId
          : seriesResponse.teams[0]?.teamId ?? "",
      ));
      setPlayersPerTeam(String(draftResponse.playersPerTeam ?? 15));
      setSelectedPlayerId((current) =>
        draftResponse.availablePlayers.some((player) => String(player.playerId) === current)
          ? current
          : String(draftResponse.availablePlayers[0]?.playerId ?? ""),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load the player distribution.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (permissionsLoading) return;
    if (!canViewSeries) {
      setError("You do not have permission to view this series.");
      setLoading(false);
      return;
    }
    void loadPage();
  }, [seriesId, permissionsLoading, canViewSeries]);

  async function runAction(action: () => Promise<SeriesPlayerDraftResponse>, success: string) {
    try {
      setBusy(true);
      setError("");
      setMessage("");
      const updated = await action();
      setDraft(updated);
      setSelectedPlayerId(String(updated.availablePlayers[0]?.playerId ?? ""));
      setMessage(success);
    } catch (err) {
      setError(err instanceof Error ? err.message : "The player distribution action failed.");
    } finally {
      setBusy(false);
    }
  }

  async function handleConfigure(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!seriesId) return;
    const target = Number(playersPerTeam);
    if (!Number.isInteger(target) || target < 2 || target > 30) {
      setError("Squad size must be between 2 and 30 players, including the captain.");
      return;
    }
    if (!teamAId || !teamBId || teamAId === teamBId) {
      setError("Select two different participating teams.");
      return;
    }
    await runAction(
      () => configureSeriesPlayerDraft(Number(seriesId), {
        teamAId: Number(teamAId),
        teamBId: Number(teamBId),
        playersPerTeam: target,
        firstPickTeamId: Number(firstPickTeamId || teamAId),
      }),
      "Player draft is ready. Captains and current team members are included automatically.",
    );
  }

  async function handlePick() {
    if (!seriesId || !draft?.nextPickTeamId || !selectedPlayerId) return;
    await runAction(
      () => createSeriesPlayerDraftPick(
        Number(seriesId),
        draft.nextPickTeamId!,
        Number(selectedPlayerId),
      ),
      "Player pick recorded.",
    );
  }

  async function handleUndo() {
    if (!seriesId) return;
    await runAction(
      () => undoLastSeriesPlayerDraftPick(Number(seriesId)),
      "Latest pick has been undone.",
    );
  }

  async function handleFinalize() {
    if (!seriesId || !draft) return;
    const confirmed = window.confirm(
      "Finalize this player distribution? Picked players will be added to the corresponding team rosters. The series-specific public squad list will be saved.",
    );
    if (!confirmed) return;
    await runAction(
      () => finalizeSeriesPlayerDraft(Number(seriesId)),
      "Player distribution finalized successfully.",
    );
  }

  if (loading) {
    return (
      <>
        <PageMeta title="Player Distribution | CricketLocal" description="Captain-based player distribution for a series." />
        <PageBreadcrumb pageTitle="Player Distribution" />
        <div className="rounded-2xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03]">
          Loading player distribution...
        </div>
      </>
    );
  }

  if (error && !series) {
    return (
      <>
        <PageMeta title="Player Distribution | CricketLocal" description="Captain-based player distribution for a series." />
        <PageBreadcrumb pageTitle="Player Distribution" />
        <div className="rounded-2xl border border-gray-200 bg-white p-6 text-sm text-error-600 dark:border-gray-800">
          {error}
        </div>
      </>
    );
  }

  if (!series || !draft) return null;

  const selectedTeamA = series.teams.find((team) => String(team.teamId) === teamAId);
  const selectedTeamB = series.teams.find((team) => String(team.teamId) === teamBId);
  const canFinalize = draft.configured &&
    draft.teams.length === 2 &&
    draft.teams.every((team) => team.playerCount === team.playersPerTeam);
  const isConfigured = draft.configured;

  return (
    <>
      <PageMeta title={`Player Distribution | ${series.name}`} description="Captain-based player distribution for this series." />
      <PageBreadcrumb pageTitle="Player Distribution" />
      <div className="space-y-6">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h1 className="text-2xl font-semibold text-gray-800 dark:text-white/90">
              Player Distribution – {series.name}
            </h1>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Captain draft is an additional option. Existing team management and manual player assignment remain unchanged.
            </p>
          </div>
          <Link to={`/series/${series.id}`} className="rounded-lg border border-gray-300 px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300">
            Back to Series
          </Link>
        </div>

        {!isConfigured && (
          <form onSubmit={handleConfigure} className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
            <h2 className="text-lg font-semibold text-gray-800 dark:text-white/90">Set Up Captain Draft</h2>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Select two participating teams. Their active captains and current roster members will be included automatically and will not be part of the available pick list.
            </p>

            <div className="mt-5 grid gap-4 md:grid-cols-2">
              <label className="block text-sm font-medium text-gray-700 dark:text-gray-300">
                Team A
                <select value={teamAId} onChange={(event) => {
                  const value = event.target.value;
                  setTeamAId(value);
                  if (firstPickTeamId !== value && firstPickTeamId !== teamBId) {
                    setFirstPickTeamId(value);
                  }
                }} required className="mt-2 h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm dark:border-gray-700 dark:bg-gray-900">
                  <option value="">Select first team</option>
                  {series.teams.map((team) => (
                    <option key={team.teamId} value={team.teamId}>
                      {team.teamName} – Captain: {team.captainName || "Not assigned"}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block text-sm font-medium text-gray-700 dark:text-gray-300">
                Team B
                <select value={teamBId} onChange={(event) => {
                  const value = event.target.value;
                  setTeamBId(value);
                  if (firstPickTeamId !== teamAId && firstPickTeamId !== value) {
                    setFirstPickTeamId(teamAId);
                  }
                }} required className="mt-2 h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm dark:border-gray-700 dark:bg-gray-900">
                  <option value="">Select second team</option>
                  {series.teams.filter((team) => String(team.teamId) !== teamAId).map((team) => (
                    <option key={team.teamId} value={team.teamId}>
                      {team.teamName} – Captain: {team.captainName || "Not assigned"}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block text-sm font-medium text-gray-700 dark:text-gray-300">
                Squad size per team (including captain)
                <input type="number" min={2} max={30} value={playersPerTeam} onChange={(event) => setPlayersPerTeam(event.target.value)} required className="mt-2 h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm dark:border-gray-700 dark:bg-gray-900" />
              </label>
              <label className="block text-sm font-medium text-gray-700 dark:text-gray-300">
                First pick
                <select value={firstPickTeamId} onChange={(event) => setFirstPickTeamId(event.target.value)} required className="mt-2 h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm dark:border-gray-700 dark:bg-gray-900">
                  <option value={teamAId}>{selectedTeamA?.teamName || "Team A"}</option>
                  <option value={teamBId}>{selectedTeamB?.teamName || "Team B"}</option>
                </select>
              </label>
            </div>
            {series.teams.length < 2 && (
              <p className="mt-4 text-sm text-amber-700">Add at least two teams to this series before starting player distribution.</p>
            )}
            <div className="mt-5 flex justify-end">
              <button type="submit" disabled={busy || !canEditSeries || series.teams.length < 2} className="rounded-lg bg-brand-500 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50">
                {busy ? "Saving..." : "Start Player Draft"}
              </button>
            </div>
          </form>
        )}

        {isConfigured && (
          <>
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03]">
              <div>
                <p className="text-sm font-semibold text-gray-800 dark:text-white/90">
                  {draft.finalized ? "Distribution completed" : draft.nextPickTeamName ? `Next pick: ${draft.nextPickTeamName}` : "All squads are full"}
                </p>
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                  {draft.availablePlayers.length} unassigned players remaining · {draft.picks.length} draft picks made
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                {!draft.finalized && canEditSeries && (
                  <button type="button" onClick={handleUndo} disabled={busy || draft.picks.length === 0} className="rounded-lg border border-gray-300 px-4 py-2 text-sm font-medium text-gray-700 disabled:opacity-40 dark:border-gray-700 dark:text-gray-300">
                    Undo Last Pick
                  </button>
                )}
                {!draft.finalized && canEditSeries && (
                  <button type="button" onClick={handleFinalize} disabled={busy || !canFinalize} className="rounded-lg bg-green-600 px-4 py-2 text-sm font-semibold text-white hover:bg-green-700 disabled:cursor-not-allowed disabled:opacity-40">
                    Finalize Distribution
                  </button>
                )}
              </div>
            </div>

            {!draft.finalized && canEditSeries && draft.nextPickTeamId && (
              <div className="rounded-2xl border border-green-200 bg-green-50 p-5 dark:border-green-500/20 dark:bg-green-500/10">
                <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
                  <label className="flex-1 text-sm font-medium text-green-900 dark:text-green-200">
                    Select player for {draft.nextPickTeamName}
                    <select value={selectedPlayerId} onChange={(event) => setSelectedPlayerId(event.target.value)} className="mt-2 h-11 w-full rounded-lg border border-green-300 bg-white px-3 text-sm text-gray-800 dark:border-green-500/30 dark:bg-gray-900 dark:text-white">
                      <option value="">Select an available player</option>
                      {draft.availablePlayers.map((player) => (
                        <option key={player.playerId} value={player.playerId}>
                          {player.playerName} – {categoryLabel(player.category)}
                        </option>
                      ))}
                    </select>
                  </label>
                  <button type="button" onClick={handlePick} disabled={busy || !selectedPlayerId || draft.availablePlayers.length === 0} className="h-11 rounded-lg bg-green-700 px-6 text-sm font-semibold text-white hover:bg-green-800 disabled:cursor-not-allowed disabled:opacity-50">
                    {busy ? "Saving..." : "Confirm Pick"}
                  </button>
                </div>
              </div>
            )}

            <div className="grid gap-4 lg:grid-cols-2">
              {draft.teams.map((team) => (
                <section key={team.teamId} className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                  <div className="flex items-start justify-between gap-3 border-b border-gray-100 pb-4 dark:border-gray-800">
                    <div>
                      <h2 className="text-lg font-semibold text-gray-800 dark:text-white/90">{team.teamName}</h2>
                      <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">Captain: {team.captainName}</p>
                    </div>
                    <span className="rounded-full bg-gray-100 px-3 py-1 text-sm font-semibold text-gray-700 dark:bg-gray-800 dark:text-gray-200">
                      {team.playerCount}/{team.playersPerTeam}
                    </span>
                  </div>
                  <div className="mt-4 space-y-2">
                    {team.players.map((player, index) => (
                      <div key={player.playerId} className="flex items-center justify-between gap-3 rounded-lg bg-gray-50 px-3 py-2 dark:bg-gray-900">
                        <div className="min-w-0">
                          <p className="truncate text-sm font-semibold text-gray-800 dark:text-white/90">
                            {index + 1}. {player.playerName}
                            {player.captain && <span className="ml-2 text-xs font-bold text-amber-600">CAPTAIN</span>}
                          </p>
                          <p className="text-xs text-gray-500 dark:text-gray-400">{categoryLabel(player.category)}</p>
                        </div>
                        {player.jerseyNumber != null && <span className="text-xs font-semibold text-gray-500">#{player.jerseyNumber}</span>}
                      </div>
                    ))}
                    {team.playerCount < team.playersPerTeam && (
                      <p className="rounded-lg border border-dashed border-gray-300 px-3 py-4 text-center text-xs text-gray-500 dark:border-gray-700">
                        {team.playersPerTeam - team.playerCount} more player(s) needed
                      </p>
                    )}
                  </div>
                </section>
              ))}
            </div>

            <div className="grid gap-4 lg:grid-cols-2">
              <section className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                <h2 className="font-semibold text-gray-800 dark:text-white/90">Remaining Players ({draft.availablePlayers.length})</h2>
                {draft.availablePlayers.length === 0 ? (
                  <p className="mt-3 text-sm text-gray-500">No unassigned players remain.</p>
                ) : (
                  <div className="mt-3 grid gap-2 sm:grid-cols-2">
                    {draft.availablePlayers.map((player) => (
                      <div key={player.playerId} className="rounded-lg bg-gray-50 px-3 py-2 dark:bg-gray-900">
                        <p className="text-sm font-medium text-gray-800 dark:text-white/90">{player.playerName}</p>
                        <p className="text-xs text-gray-500 dark:text-gray-400">{categoryLabel(player.category)}</p>
                      </div>
                    ))}
                  </div>
                )}
              </section>

              <section className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
                <h2 className="font-semibold text-gray-800 dark:text-white/90">Draft Pick History</h2>
                {draft.picks.length === 0 ? (
                  <p className="mt-3 text-sm text-gray-500">No picks have been made yet.</p>
                ) : (
                  <div className="mt-3 max-h-80 space-y-2 overflow-y-auto">
                    {draft.picks.map((pick) => (
                      <div key={pick.pickNumber} className="flex items-center justify-between rounded-lg bg-gray-50 px-3 py-2 dark:bg-gray-900">
                        <div>
                          <p className="text-sm font-semibold text-gray-800 dark:text-white/90">#{pick.pickNumber} {pick.playerName}</p>
                          <p className="text-xs text-gray-500 dark:text-gray-400">{pick.teamName} · {categoryLabel(pick.category)}</p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            </div>
          </>
        )}

        {error && <p className="rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 dark:bg-red-500/10 dark:text-red-400">{error}</p>}
        {message && <p className="rounded-lg bg-green-50 px-4 py-3 text-sm text-green-700 dark:bg-green-500/10 dark:text-green-400">{message}</p>}
        {!canEditSeries && (
          <p className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
            You have read-only access to this series. An administrator with Series Edit permission can operate the draft.
          </p>
        )}
        <div className="rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-800 dark:border-blue-500/20 dark:bg-blue-500/10 dark:text-blue-300">
          To share the squads publicly, open Series Details and generate or copy the existing public series link. The public page will display this series-specific draft and its roster snapshot.
          <div className="mt-2">
            <Link to={`/series/${series.id}`} className="font-semibold underline">Open Series Details and Public Link settings</Link>
          </div>
        </div>
      </div>
    </>
  );
}
