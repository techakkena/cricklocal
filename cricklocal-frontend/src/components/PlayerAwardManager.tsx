import { API_BASE_URL } from "../api/apiClient";
import { useEffect, useState } from "react";
import {
  finalizeManOfTheMatch,
  finalizeManOfTheSeries,
  getMatchAwardCandidates,
  getSeriesAwardCandidates,
} from "../api/playerAwardsApi";
import type {
  PlayerAwardCandidateResponse,
  PlayerAwardResponse,
} from "../api/playerAwardsApi";

interface PlayerAwardManagerProps {
  scope: "match" | "series";
  recordId: number;
  completed: boolean;
  canEdit: boolean;
  award: PlayerAwardResponse | null;
}

function formatAwardDate(value: string | null | undefined): string {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

function candidateSummary(candidate: PlayerAwardCandidateResponse): string {
  const parts: string[] = [];
  if (candidate.battingRuns > 0) parts.push(`${candidate.battingRuns} runs`);
  if (candidate.wickets > 0) parts.push(`${candidate.wickets} wickets`);
  if (candidate.catches > 0) parts.push(`${candidate.catches} catches`);
  if (candidate.runOuts > 0) parts.push(`${candidate.runOuts} run-outs`);
  if (candidate.stumpings > 0) parts.push(`${candidate.stumpings} stumpings`);
  return parts.length > 0 ? parts.join(" · ") : "Played";
}

export default function PlayerAwardManager({
  scope,
  recordId,
  completed,
  canEdit,
  award,
}: PlayerAwardManagerProps) {
  const [currentAward, setCurrentAward] = useState<PlayerAwardResponse | null>(award);
  const [open, setOpen] = useState(false);
  const [candidates, setCandidates] = useState<PlayerAwardCandidateResponse[]>([]);
  const [selectedPlayerId, setSelectedPlayerId] = useState<number | "">(
    award?.playerId ?? "",
  );
  const [reason, setReason] = useState(award?.reason ?? "");
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  useEffect(() => {
    setCurrentAward(award);
    setSelectedPlayerId(award?.playerId ?? "");
    setReason(award?.reason ?? "");
  }, [award]);

  async function openEditor() {
    setError("");
    setMessage("");
    setOpen(true);
    setSelectedPlayerId(currentAward?.playerId ?? "");
    setReason(currentAward?.reason ?? "");

    try {
      setLoading(true);
      const response = scope === "match"
        ? await getMatchAwardCandidates(recordId)
        : await getSeriesAwardCandidates(recordId);
      setCandidates(response);
      if (response.length === 0) {
        setError("No eligible players were found in the completed playing lineups.");
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load award candidates.");
    } finally {
      setLoading(false);
    }
  }

  async function saveAward() {
    if (selectedPlayerId === "") {
      setError("Please select a player.");
      return;
    }

    try {
      setSaving(true);
      setError("");
      setMessage("");

      const request = {
        playerId: selectedPlayerId,
        reason: reason.trim() || undefined,
      };
      const saved = scope === "match"
        ? await finalizeManOfTheMatch(recordId, request)
        : await finalizeManOfTheSeries(recordId, request);

      setCurrentAward(saved);
      setSelectedPlayerId(saved.playerId);
      setReason(saved.reason ?? "");
      setOpen(false);
      setMessage(`${scope === "match" ? "Man of the Match" : "Man of the Series"} finalised successfully.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to finalise the award.");
    } finally {
      setSaving(false);
    }
  }

  const awardTitle = scope === "match" ? "Man of the Match" : "Man of the Series";

  return (
    <section className="rounded-2xl border border-amber-200 bg-amber-50/70 p-5 dark:border-amber-900/40 dark:bg-amber-950/10">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wide text-amber-700 dark:text-amber-400">
            Player Award
          </p>
          <h3 className="mt-1 text-lg font-bold text-gray-800 dark:text-white/90">
            {awardTitle}
          </h3>
          {currentAward ? (
            <div className="mt-3 flex flex-col items-start gap-3 sm:flex-row sm:items-center">
              {currentAward.photoUrl && (
                <img
                  src={`${API_BASE_URL}${currentAward.photoUrl}`}
                  alt={currentAward.playerName}
                  className="h-24 w-24 rounded-full border-4 border-amber-300 bg-white object-cover shadow-md"
                  onError={(event) => event.currentTarget.remove()}
                />
              )}
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-amber-700 dark:text-amber-400">Congratulations!</p>
                <p className="mt-1 text-xl font-semibold text-amber-900 dark:text-amber-300">
                  {currentAward.playerName}
                </p>
                {currentAward.reason && (
                  <p className="mt-1 text-sm text-gray-600 dark:text-gray-300">
                    {currentAward.reason}
                  </p>
                )}
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                  Finalised{currentAward.finalizedByName ? ` by ${currentAward.finalizedByName}` : ""}
                  {formatAwardDate(currentAward.finalizedAt)
                    ? ` · ${formatAwardDate(currentAward.finalizedAt)}`
                    : ""}
                </p>
              </div>
            </div>
          ) : (
            <p className="mt-1 text-sm text-gray-600 dark:text-gray-400">
              {completed ? "Award is awaiting selection." : "Available after the match or series is completed."}
            </p>
          )}
        </div>

        {canEdit && completed && (
          <button
            type="button"
            onClick={openEditor}
            disabled={loading || saving}
            className="rounded-lg bg-amber-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {currentAward ? "Change Award" : `Finalise ${scope === "match" ? "MOM" : "MOS"}`}
          </button>
        )}
      </div>

      {message && (
        <p className="mt-3 text-sm text-green-700 dark:text-green-400">{message}</p>
      )}

      {open && (
        <div className="mt-5 space-y-4 border-t border-amber-200 pt-5 dark:border-amber-900/40">
          <div>
            <label className="mb-2 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Select player
            </label>
            <select
              value={selectedPlayerId}
              onChange={(event) => setSelectedPlayerId(event.target.value ? Number(event.target.value) : "")}
              disabled={loading || saving || candidates.length === 0}
              className="w-full rounded-lg border border-gray-300 bg-white px-3 py-3 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white"
            >
              <option value="">Choose a player</option>
              {candidates.map((candidate) => (
                <option key={candidate.playerId} value={candidate.playerId}>
                  {candidate.playerName} — {candidateSummary(candidate)} · Guide {candidate.recommendationScore.toFixed(2)}
                </option>
              ))}
            </select>
            {loading && <p className="mt-2 text-xs text-gray-500">Loading eligible players...</p>}
            <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
              The guide score is only a shortlist aid. The organiser makes the final selection.
            </p>
          </div>

          <div>
            <label className="mb-2 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Award reason (optional)
            </label>
            <textarea
              rows={3}
              maxLength={500}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              disabled={saving}
              placeholder="Describe the player's contribution..."
              className="w-full rounded-lg border border-gray-300 bg-white px-3 py-2.5 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white"
            />
          </div>

          {error && <p className="text-sm text-red-600 dark:text-red-400">{error}</p>}

          <div className="flex flex-wrap gap-3">
            <button
              type="button"
              onClick={saveAward}
              disabled={loading || saving || candidates.length === 0 || selectedPlayerId === ""}
              className="rounded-lg bg-green-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-green-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {saving ? "Saving..." : "Save Award"}
            </button>
            <button
              type="button"
              onClick={() => { setOpen(false); setError(""); }}
              disabled={saving}
              className="rounded-lg border border-gray-300 px-5 py-2.5 text-sm font-medium text-gray-700 hover:bg-white dark:border-gray-700 dark:text-gray-300 dark:hover:bg-gray-800"
            >
              Cancel
            </button>
          </div>
        </div>
      )}
    </section>
  );
}
