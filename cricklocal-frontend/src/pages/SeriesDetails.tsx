import { API_BASE_URL } from "../api/apiClient";
import { usePermissions } from "../context/PermissionContext";
import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import PrintReportButton from "../components/common/PrintReportButton";
import SeriesResultBanner from "../components/common/SeriesResultBanner";
import PlayerAwardManager from "../components/PlayerAwardManager";
import Badge from "../components/ui/badge/Badge";
import {
  getSeriesDetails,
  getSeriesPublicAccess,
  generateSeriesPublicAccess,
  revokeSeriesPublicAccess,
  getSeriesStages,
  updateSeriesStages,
  withdrawTeamFromSeries,
} from "../api/seriesApi";

import type {
  SeriesPublicAccessResponse,
  SeriesStageResponse,
} from "../api/seriesApi";
import type {
  SeriesDetailsResponse,
  SeriesMatchResponse,
  SeriesStatus,
} from "../api/types";

function formatDate(value: string | null) {
  if (!value) {
    return "—";
  }

  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) {
    return "—";
  }

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(date);
}

function formatDateTime(value: string | null) {
  if (!value) {
    return "Schedule not set";
  }

  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "Schedule not set";
  }

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
}

function getSeriesBadgeColor(
  status: SeriesStatus,
): "success" | "warning" | "error" | "info" {
  switch (status) {
    case "LIVE":
      return "success";
    case "COMPLETED":
      return "info";
    case "CANCELLED":
      return "error";
    default:
      return "warning";
  }
}

function getMatchBadgeColor(
  status: SeriesMatchResponse["status"],
): "success" | "warning" | "error" | "info" {
  switch (status) {
    case "LIVE":
      return "success";
    case "COMPLETED":
      return "info";
    case "ABANDONED":
    case "CANCELLED":
      return "error";
    default:
      return "warning";
  }
}

function FixtureTeams({ match }: { match: SeriesMatchResponse }) {
  if (match.teams.length === 0) {
    return <span className="text-sm text-gray-500">Teams not assigned</span>;
  }

  return (
    <div className="space-y-1">
      {match.teams.map((team) => (
        <div key={team.teamId} className="text-sm font-medium text-gray-800 dark:text-white/90">
          {team.teamName}
        </div>
      ))}
    </div>
  );
}

type SeriesLeaderboardItem = {
  rank: number;
  playerId: number;
  playerName: string;
  value: string;
  details: string;
};

function SeriesLeaderboardCard({
  title,
  metricLabel,
  items,
}: {
  title: string;
  metricLabel: string;
  items: SeriesLeaderboardItem[];
})
{
  return (
    <div className="min-w-0 rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
      <div className="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
        <h3 className="font-semibold text-gray-800 dark:text-white/90">
          {title}
        </h3>
        <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
          Top five performers in this series
        </p>
      </div>

      {items.length === 0 ? (
        <div className="p-6 text-center text-sm text-gray-500 dark:text-gray-400">
          No completed-match statistics available yet.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="min-w-full">
            <thead className="bg-gray-50 dark:bg-white/[0.03]">
              <tr>
                <th className="px-3 py-3 text-left text-xs font-semibold text-gray-500">
                  #
                </th>
                <th className="px-3 py-3 text-left text-xs font-semibold text-gray-500">
                  Player
                </th>
                <th className="px-3 py-3 text-right text-xs font-semibold text-gray-500">
                  {metricLabel}
                </th>
              </tr>
            </thead>

            <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
              {items.map((item) => (
                <tr key={item.playerId}>
                  <td className="px-3 py-3 text-sm font-semibold text-gray-400">
                    {item.rank}
                  </td>

                  <td className="px-3 py-3">
                    <p className="whitespace-nowrap text-sm font-medium text-gray-800 dark:text-white/90">
                      {item.playerName}
                    </p>
                    <p className="mt-1 whitespace-nowrap text-xs text-gray-500 dark:text-gray-400">
                      {item.details}
                    </p>
                  </td>

                  <td className="whitespace-nowrap px-3 py-3 text-right text-sm font-bold text-gray-800 dark:text-white/90">
                    {item.value}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

export default function SeriesDetails() {
  const { seriesId } = useParams<{ seriesId: string }>();
  const navigate = useNavigate();
  const { hasPermission, loading: permissionsLoading } = usePermissions();

  const canViewSeries = hasPermission("SERIES", "VIEW");
  const canViewMatches = hasPermission("MATCHES", "VIEW");
  const canViewScorecards = hasPermission("SCORECARDS", "VIEW");
  const canEditSeries = hasPermission("SERIES", "EDIT");

  const [withdrawingTeamId, setWithdrawingTeamId] =
    useState<number | null>(null);

  const [withdrawError, setWithdrawError] = useState("");
  const [withdrawMessage, setWithdrawMessage] = useState("");

  const [publicAccess, setPublicAccess] =
    useState<SeriesPublicAccessResponse | null>(null);
  const [publicLinkLoading, setPublicLinkLoading] = useState(false);
  const [publicLinkBusy, setPublicLinkBusy] = useState(false);
  const [publicLinkMessage, setPublicLinkMessage] = useState("");
  const [publicLinkError, setPublicLinkError] = useState("");

  const [details, setDetails] = useState<SeriesDetailsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  type StageDraft = {
    id?: number;
    stageNumber: number;
    name: string;
  };

  const [stages, setStages] = useState<SeriesStageResponse[]>([]);
  const [stageDraft, setStageDraft] = useState<StageDraft[]>([]);
  const [newStageName, setNewStageName] = useState("");

  const [stagesLoading, setStagesLoading] = useState(false);
  const [stagesSaving, setStagesSaving] = useState(false);
  const [stagesError, setStagesError] = useState("");
  const [stagesMessage, setStagesMessage] = useState("");

  // Load series details
  useEffect(() => {
    let cancelled = false;

    async function loadDetails() {
      if (!seriesId || !Number.isInteger(Number(seriesId))) {
        setError("Invalid series identifier.");
        setLoading(false);
        return;
      }

      if (permissionsLoading) {
        setLoading(true);
        return;
      }

      if (!canViewSeries) {
        setDetails(null);
        setError("You do not have permission to view series details.");
        setLoading(false);
        return;
      }

      try {
        setLoading(true);
        setError("");

        const response = await getSeriesDetails(Number(seriesId));

        if (!cancelled) {
          setDetails(response);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : "Unable to load series details.",
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    loadDetails();

    return () => {
      cancelled = true;
    };
  }, [seriesId, permissionsLoading, canViewSeries]);

  // Load tournament stages
  useEffect(() => {
    let cancelled = false;

    async function loadStages() {
      if (
        !seriesId ||
        !Number.isInteger(Number(seriesId)) ||
        permissionsLoading
      ) {
        return;
      }

      if (!canViewSeries) {
        setStages([]);
        setStageDraft([]);
        setStagesLoading(false);
        return;
      }

      try {
        setStagesLoading(true);
        setStagesError("");

        const response = await getSeriesStages(Number(seriesId));

        if (!cancelled) {
          setStages(response);
          setStageDraft(response);
        }
      } catch (err) {
        if (!cancelled) {
          setStagesError(
            err instanceof Error
              ? err.message
              : "Unable to load tournament stages.",
          );
        }
      } finally {
        if (!cancelled) {
          setStagesLoading(false);
        }
      }
    }

    void loadStages();

    return () => {
      cancelled = true;
    };
  }, [seriesId, permissionsLoading, canViewSeries]);

  // Add a new tournament stage
  function handleAddStage() {
    const name = newStageName.trim();

    if (!name) {
      setStagesError("Please enter a stage name.");
      return;
    }

    const duplicate = stageDraft.some(
      (stage) => stage.name.trim().toLowerCase() === name.toLowerCase(),
    );

    if (duplicate) {
      setStagesError("A stage with this name already exists.");
      return;
    }

    setStageDraft((current) => [
      ...current,
      {
        stageNumber: current.length + 1,
        name,
      },
    ]);

    setNewStageName("");
    setStagesError("");
    setStagesMessage("");
  }

  // Rename a stage
  function handleStageNameChange(index: number, name: string) {
    setStageDraft((current) =>
      current.map((stage, stageIndex) =>
        stageIndex === index ? { ...stage, name } : stage,
      ),
    );

    setStagesMessage("");
  }

  // Remove a stage from the draft
  function handleRemoveStage(index: number) {
    if (stageDraft.length <= 1) {
      setStagesError("At least one tournament stage is required.");
      return;
    }

    setStageDraft((current) =>
      current
        .filter((_, stageIndex) => stageIndex !== index)
        .map((stage, stageIndex) => ({
          ...stage,
          stageNumber: stageIndex + 1,
        })),
    );

    setStagesError("");
    setStagesMessage("");
  }

  // Reorder stages
  function handleMoveStage(index: number, direction: -1 | 1) {
    const targetIndex = index + direction;

    if (targetIndex < 0 || targetIndex >= stageDraft.length) {
      return;
    }

    setStageDraft((current) => {
      const updated = [...current];

      [updated[index], updated[targetIndex]] = [
        updated[targetIndex],
        updated[index],
      ];

      return updated.map((stage, stageIndex) => ({
        ...stage,
        stageNumber: stageIndex + 1,
      }));
    });

    setStagesError("");
    setStagesMessage("");
  }

  // Save tournament stages
  async function handleSaveStages() {
    if (!seriesId) return;

    if (stageDraft.length === 0) {
      setStagesError("At least one tournament stage is required.");
      return;
    }

    const names = stageDraft.map((stage) => stage.name.trim());

    if (names.some((name) => !name)) {
      setStagesError("Every stage must have a name.");
      return;
    }

    if (new Set(names.map((name) => name.toLowerCase())).size !== names.length) {
      setStagesError("Stage names must be unique.");
      return;
    }

    try {
      setStagesSaving(true);
      setStagesError("");
      setStagesMessage("");

      const response = await updateSeriesStages(Number(seriesId), {
        stages: stageDraft.map((stage, index) => ({
          id: stage.id,
          stageNumber: index + 1,
          name: stage.name.trim(),
        })),
      });

      setStages(response);
      setStageDraft(response);
      setStagesMessage("Tournament stages saved successfully.");
    } catch (err) {
      setStagesError(
        err instanceof Error
          ? err.message
          : "Unable to save tournament stages.",
      );
    } finally {
      setStagesSaving(false);
    }
  }

  // Load existing public-link status for users with SERIES.EDIT
  useEffect(() => {
    let cancelled = false;

    async function loadPublicAccess() {
      if (
        !seriesId ||
        !Number.isInteger(Number(seriesId)) ||
        permissionsLoading ||
        !canEditSeries
      ) {
        return;
      }

      try {
        setPublicLinkLoading(true);
        setPublicLinkError("");

        const response = await getSeriesPublicAccess(Number(seriesId));

        if (!cancelled) {
          setPublicAccess(response);
        }
      } catch (err) {
        if (!cancelled) {
          setPublicLinkError(
            err instanceof Error
              ? err.message
              : "Unable to load public-link status.",
          );
        }
      } finally {
        if (!cancelled) {
          setPublicLinkLoading(false);
        }
      }
    }

    void loadPublicAccess();

    return () => {
      cancelled = true;
    };
  }, [seriesId, permissionsLoading, canEditSeries]);

  // Generate or retrieve the active public link
  async function handleGeneratePublicLink() {
    if (!seriesId) return;

    try {
      setPublicLinkBusy(true);
      setPublicLinkError("");
      setPublicLinkMessage("");

      const response = await generateSeriesPublicAccess(Number(seriesId));

      setPublicAccess(response);
      setPublicLinkMessage("Public series link is ready.");
    } catch (err) {
      setPublicLinkError(
        err instanceof Error
          ? err.message
          : "Unable to generate public link.",
      );
    } finally {
      setPublicLinkBusy(false);
    }
  }

  // Copy the public link
  async function handleCopyPublicLink() {
    if (!publicAccess?.active || !publicAccess.accessToken) return;

    const publicUrl =
      `${window.location.origin}/series/public/${publicAccess.accessToken}`;

    try {
      await navigator.clipboard.writeText(publicUrl);
      setPublicLinkMessage("Public link copied successfully.");
      setPublicLinkError("");
    } catch {
      setPublicLinkError("Unable to copy the link. Please copy it manually.");
    }
  }

  // Revoke the active public link
  async function handleRevokePublicLink() {
    if (!seriesId) return;

    if (
      !window.confirm(
        "Are you sure you want to revoke this public series link?",
      )
    ) {
      return;
    }

    try {
      setPublicLinkBusy(true);
      setPublicLinkError("");
      setPublicLinkMessage("");

      await revokeSeriesPublicAccess(Number(seriesId));

      const response = await getSeriesPublicAccess(Number(seriesId));
      setPublicAccess(response);

      setPublicLinkMessage("Public series link has been revoked.");
    } catch (err) {
      setPublicLinkError(
        err instanceof Error ? err.message : "Unable to revoke public link.",
      );
    } finally {
      setPublicLinkBusy(false);
    }
  }

  async function handleWithdrawTeam(teamId: number, teamName: string) {
    if (!seriesId || !canEditSeries || withdrawingTeamId !== null) {
      return;
    }

    const confirmed = window.confirm(
      `Are you sure you want to withdraw ${teamName} from ${series.name}?\n\n` +
      "Its scheduled, not-started fixture matches may be removed. " +
      "Matches that have already started cannot be withdrawn."
    );

    if (!confirmed) {
      return;
    }

    try {
      setWithdrawingTeamId(teamId);
      setWithdrawError("");
      setWithdrawMessage("");

      await withdrawTeamFromSeries(Number(seriesId), teamId);

      // Reload series details after withdrawal
      const response = await getSeriesDetails(Number(seriesId));
      setDetails(response);

      setWithdrawMessage(
        `${teamName} has been withdrawn from the series successfully.`
      );
    } catch (err) {
      setWithdrawError(
        err instanceof Error
          ? err.message
          : "Unable to withdraw the team from this series."
      );
    } finally {
      setWithdrawingTeamId(null);
    }
  }

  if (loading) {
    return (
      <>
        <PageMeta title="Series Details | CricketLocal" description="Series fixtures, results and standings." />
        <PageBreadcrumb pageTitle="Series Details" />
        <div className="rounded-2xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-400">
          Loading series details...
        </div>
      </>
    );
  }

  if (error || !details) {
    return (
      <>
        <PageMeta title="Series Details | CricketLocal" description="Series fixtures, results and standings." />
        <PageBreadcrumb pageTitle="Series Details" />
        <div className="space-y-4 rounded-2xl border border-gray-200 bg-white p-6 dark:border-gray-800 dark:bg-white/[0.03]">
          <p className="text-sm text-error-600 dark:text-error-400">
            {error || "Series not found."}
          </p>
          <button
            type="button"
            onClick={() => navigate("/series")}
            className="rounded-lg border border-gray-300 px-4 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
          >
            Back to Series
          </button>
        </div>
      </>
    );
  }

  const {
    series,
    matches,
    standings,
    topBatsmen: rawTopBatsmen,
    topBowlers: rawTopBowlers,
    topFielders: rawTopFielders,
  } = details;

  const topBatsmen = (rawTopBatsmen ?? []).map((player) => ({
    rank: player.rank,
    playerId: player.playerId,
    playerName: player.playerName,
    value: `${player.runs} runs`,
    details: `${player.ballsFaced} balls · ${player.fours} fours · ${player.sixes} sixes`,
  }));

  const topBowlers = (rawTopBowlers ?? []).map((player) => {
    const overs = `${Math.floor(player.ballsBowled / 6)}.${player.ballsBowled % 6}`;
    const economy =
      player.ballsBowled > 0
        ? (player.runsConceded / (player.ballsBowled / 6)).toFixed(2)
        : "0.00";

    return {
      rank: player.rank,
      playerId: player.playerId,
      playerName: player.playerName,
      value: `${player.wickets} wickets`,
      details: `${overs} overs · ${player.runsConceded} runs · Econ ${economy}`,
    };
  });

  const topFielders = (rawTopFielders ?? []).map((player) => ({
    rank: player.rank,
    playerId: player.playerId,
    playerName: player.playerName,
    value: `${player.dismissals} dismissals`,
    details: `${player.catches} catches · ${player.runOuts} run-outs · ${player.stumpings} stumpings`,
  }));
  const finalMatches = matches.filter(
    (match) => match.status === "COMPLETED" || match.status === "ABANDONED",
  ).length;
  const upcomingMatches = matches.filter(
    (match) => match.status === "SCHEDULED",
  ).length;
  const liveMatches = matches.filter((match) => match.status === "LIVE").length;
  const stageChangesPending =
  stageDraft.length !== stages.length ||
  stageDraft.some(
    (stage, index) =>
      stage.id !== stages[index]?.id ||
      stage.name.trim() !== stages[index]?.name ||
      index + 1 !== stages[index]?.stageNumber,
  );

  return (
    <>
      <PageMeta
        title={`${series.name} | CricketLocal`}
        description="Series fixtures, match results and points table."
      />
      <div className="cricklocal-no-print">
        <PageBreadcrumb pageTitle="Series Details" />
      </div>

      <div className="cricklocal-print-root space-y-6">
        <SeriesResultBanner status={series.status} standings={standings} />
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <Link
                to="/series"
                className="cricklocal-no-print text-sm font-medium text-brand-500 hover:text-brand-600"
              >
                ← Back to Series
              </Link>
              <div className="mt-3 flex flex-wrap items-center gap-3">
                <h2 className="text-xl font-semibold text-gray-800 dark:text-white/90">
                  {series.name}
                </h2>
                <Badge size="sm" color={getSeriesBadgeColor(series.status)}>
                  {series.status}
                </Badge>
              </div>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                {formatDate(series.startDate)}{series.endDate ? ` – ${formatDate(series.endDate)}` : ""}
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-3 text-sm text-gray-500 dark:text-gray-400">
              <PrintReportButton />
              <span>Series #{series.id}</span>
            </div>
          </div>

          <div className="mt-6 grid grid-cols-2 gap-3 lg:grid-cols-4">
            <div className="rounded-xl bg-gray-50 p-4 dark:bg-white/[0.04]">
              <p className="text-xs text-gray-500 dark:text-gray-400">Total Fixtures</p>
              <p className="mt-1 text-2xl font-semibold text-gray-800 dark:text-white/90">
                {series.totalMatches}
              </p>
            </div>
            <div className="rounded-xl bg-gray-50 p-4 dark:bg-white/[0.04]">
              <p className="text-xs text-gray-500 dark:text-gray-400">Final Outcomes</p>
              <p className="mt-1 text-2xl font-semibold text-gray-800 dark:text-white/90">
                {finalMatches}
              </p>
            </div>
            <div className="rounded-xl bg-gray-50 p-4 dark:bg-white/[0.04]">
              <p className="text-xs text-gray-500 dark:text-gray-400">Upcoming</p>
              <p className="mt-1 text-2xl font-semibold text-gray-800 dark:text-white/90">
                {upcomingMatches}
              </p>
            </div>
            <div className="rounded-xl bg-gray-50 p-4 dark:bg-white/[0.04]">
              <p className="text-xs text-gray-500 dark:text-gray-400">Live Now</p>
              <p className="mt-1 text-2xl font-semibold text-gray-800 dark:text-white/90">
                {liveMatches}
              </p>
            </div>
          </div>
        </div>
        {series.status === "COMPLETED" && (
          <PlayerAwardManager
            scope="series"
            recordId={series.id}
            completed
            canEdit={canEditSeries}
            award={series.manOfTheSeries ?? null}
          />
        )}
        {canEditSeries && (
        <div className="cricklocal-no-print rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div>
            <h3 className="font-semibold text-gray-800 dark:text-white/90">
              Public Series Link
            </h3>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Share this link with anyone to view series fixtures, results,
              points table and player performance without signing in.
            </p>
          </div>

          {publicLinkLoading ? (
            <p className="mt-4 text-sm text-gray-500">
              Checking public-link status...
            </p>
          ) : publicAccess?.active && publicAccess.accessToken ? (
            <div className="mt-4 space-y-3">
              <input
                type="text"
                readOnly
                value={`${window.location.origin}/series/public/${publicAccess.accessToken}`}
                className="w-full rounded-lg border border-gray-300 bg-gray-50 px-4 py-3 text-sm text-gray-700 dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300"
              />

              <div className="flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={handleCopyPublicLink}
                  disabled={publicLinkBusy}
                  className="rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600 disabled:opacity-50"
                >
                  Copy Public Link
                </button>

                <button
                  type="button"
                  onClick={handleRevokePublicLink}
                  disabled={publicLinkBusy}
                  className="rounded-lg border border-error-300 px-4 py-2 text-sm font-medium text-error-600 hover:bg-error-50 disabled:opacity-50 dark:border-error-500/30 dark:text-error-400"
                >
                  Revoke Link
                </button>
              </div>
            </div>
          ) : (
            <div className="mt-4">
              <button
                type="button"
                onClick={handleGeneratePublicLink}
                disabled={publicLinkBusy}
                className="rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600 disabled:opacity-50"
              >
                {publicLinkBusy ? "Generating..." : "Generate Public Link"}
              </button>
            </div>
          )}

          {publicLinkMessage && (
            <p className="mt-3 text-sm text-green-600 dark:text-green-400">
              {publicLinkMessage}
            </p>
          )}

          {publicLinkError && (
            <p className="mt-3 text-sm text-error-600 dark:text-error-400">
              {publicLinkError}
            </p>
          )}
        </div>
      )}
      {/* Tournament Stage Management */}
      <div className="cricklocal-no-print rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="flex flex-col gap-3 border-b border-gray-100 px-5 py-4 sm:flex-row sm:items-center sm:justify-between dark:border-gray-800">
          <div>
            <h3 className="font-semibold text-gray-800 dark:text-white/90">
              Tournament Stages
            </h3>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Configure the stages and their progression order.
            </p>
          </div>

          {canEditSeries && (
            <button
              type="button"
              onClick={handleSaveStages}
              disabled={!stageChangesPending || stagesSaving || stagesLoading}
              className="rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {stagesSaving ? "Saving..." : "Save Stages"}
            </button>
          )}
        </div>

        {stagesLoading ? (
          <div className="p-6 text-center text-sm text-gray-500 dark:text-gray-400">
            Loading tournament stages...
          </div>
        ) : (
          <div className="space-y-3 p-5">
            {stageDraft.length === 0 ? (
              <p className="text-sm text-gray-500 dark:text-gray-400">
                No tournament stages configured yet.
              </p>
            ) : (
              stageDraft.map((stage, index) => (
                <div
                  key={stage.id ?? `new-stage-${index}`}
                  className="flex flex-col gap-3 rounded-xl border border-gray-200 p-3 sm:flex-row sm:items-center dark:border-gray-700"
                >
                  <div className="w-24 shrink-0">
                    <span className="text-xs font-semibold uppercase text-gray-500 dark:text-gray-400">
                      Stage {index + 1}
                    </span>
                  </div>

                  <input
                    type="text"
                    maxLength={60}
                    value={stage.name}
                    disabled={!canEditSeries}
                    onChange={(event) =>
                      handleStageNameChange(index, event.target.value)
                    }
                    className="min-w-0 flex-1 rounded-lg border border-gray-300 bg-transparent px-3 py-2 text-sm text-gray-800 outline-none focus:border-brand-500 disabled:opacity-70 dark:border-gray-700 dark:text-white"
                    placeholder="Enter stage name"
                  />

                  {canEditSeries && (
                    <div className="flex shrink-0 gap-2">
                      <button
                        type="button"
                        onClick={() => handleMoveStage(index, -1)}
                        disabled={index === 0}
                        title="Move up"
                        className="rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-30 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-gray-800"
                      >
                        ↑
                      </button>

                      <button
                        type="button"
                        onClick={() => handleMoveStage(index, 1)}
                        disabled={index === stageDraft.length - 1}
                        title="Move down"
                        className="rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-700 hover:bg-gray-50 disabled:opacity-30 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-gray-800"
                      >
                        ↓
                      </button>

                      <button
                        type="button"
                        onClick={() => handleRemoveStage(index)}
                        className="rounded-lg border border-red-300 px-3 py-2 text-sm text-red-600 hover:bg-red-50 dark:border-red-900 dark:hover:bg-red-950"
                      >
                        Remove
                      </button>
                    </div>
                  )}
                </div>
              ))
            )}
            {canEditSeries && (
              <div className="flex flex-col gap-2 pt-3 sm:flex-row">
                <input
                  type="text"
                  maxLength={60}
                  value={newStageName}
                  onChange={(event) => setNewStageName(event.target.value)}
                  onKeyDown={(event) => {
                    if (event.key === "Enter") {
                      event.preventDefault();
                      handleAddStage();
                    }
                  }}
                  placeholder="New stage name (e.g. Qualifier)"
                  className="min-w-0 flex-1 rounded-lg border border-gray-300 bg-transparent px-3 py-2 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white"
                />

                <button
                  type="button"
                  onClick={handleAddStage}
                  className="rounded-lg border border-brand-500 px-4 py-2 text-sm font-medium text-brand-600 hover:bg-brand-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
                >
                  + Add Stage
                </button>
              </div>
            )}

            {stagesError && (
              <p className="text-sm text-error-600 dark:text-error-400">
                {stagesError}
              </p>
            )}

            {stagesMessage && (
              <p className="text-sm text-green-600 dark:text-green-400">
                {stagesMessage}
              </p>
            )}

            {canEditSeries && (
              <p className="text-xs text-gray-500 dark:text-gray-400">
                Changes are applied only after selecting Save Stages. Stages already
                used by teams or fixtures may not be removed or reordered.
              </p>
            )}
          </div>
        )}
      </div>
        <div className="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
            <h3 className="font-semibold text-gray-800 dark:text-white/90">
              Fixtures & Results
            </h3>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Completed and abandoned matches remain in the series history.
            </p>
          </div>

          {matches.length === 0 ? (
            <div className="p-8 text-center text-sm text-gray-500 dark:text-gray-400">
              No fixtures have been created for this series yet.
            </div>
          ) : (
            <div className="divide-y divide-gray-100 dark:divide-gray-800">
              {matches.map((match) => (
                <div
                  key={match.id}
                  className="flex flex-col gap-4 px-5 py-4 lg:flex-row lg:items-center lg:justify-between"
                >
                  <div className="flex min-w-0 flex-1 flex-col gap-2 sm:flex-row sm:items-start sm:gap-5">
                    <div className="min-w-20">
                      <p className="text-xs text-gray-500 dark:text-gray-400">
                        Match {match.matchNumber ?? "—"}
                      </p>
                      <Badge size="sm" color={getMatchBadgeColor(match.status)}>
                        {match.status}
                      </Badge>
                    </div>

                    <div className="min-w-0 flex-1">
                      <p className="font-medium text-gray-800 dark:text-white/90">
                        {match.name}
                      </p>
                      <div className="mt-2">
                        <FixtureTeams match={match} />
                      </div>
                      {match.resultText && (
                        <p className="mt-2 text-sm font-medium text-brand-600 dark:text-brand-400">
                          {match.resultText}
                        </p>
                      )}
                      {match.manOfTheMatch && (
                        <div className="mt-3 flex items-center gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 dark:border-amber-900/40 dark:bg-amber-950/10">
                          {match.manOfTheMatch.photoUrl && (
                            <img
                              src={`${API_BASE_URL}${match.manOfTheMatch.photoUrl}`}
                              alt={match.manOfTheMatch.playerName}
                              className="h-14 w-14 shrink-0 rounded-full border-2 border-amber-300 bg-white object-cover"
                              onError={(event) => event.currentTarget.remove()}
                            />
                          )}
                          <div>
                            <p className="text-[10px] font-bold uppercase tracking-wider text-amber-700 dark:text-amber-400">Congratulations · Man of the Match</p>
                            <p className="text-sm font-bold text-amber-900 dark:text-amber-300">{match.manOfTheMatch.playerName}</p>
                            {match.manOfTheMatch.reason && (
                              <p className="mt-0.5 text-xs text-amber-800 dark:text-amber-400">{match.manOfTheMatch.reason}</p>
                            )}
                          </div>
                        </div>
                      )}
                      <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
                        {formatDateTime(match.scheduledAt)}
                        {match.venue ? ` · ${match.venue}` : ""}
                      </p>
                    </div>
                  </div>

                  <div className="cricklocal-no-print flex shrink-0 gap-2">
                    {match.status === "COMPLETED" && canViewScorecards && (
                      <Link
                        to={`/scorecards/${match.id}`}
                        className="rounded-lg bg-brand-50 px-3 py-2 text-sm font-medium text-brand-600 hover:bg-brand-100 dark:bg-brand-500/10 dark:text-brand-400"
                      >
                        View Scorecard
                      </Link>
                    )}

                    {match.status !== "COMPLETED" && canViewMatches && (
                      <Link
                        to={`/matches/${match.id}`}
                        className="rounded-lg border border-gray-300 px-3 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-gray-800"
                      >
                        {match.status === "SCHEDULED" ? "View Match" : "Match Details"}
                      </Link>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
        {/* Series Performance */}
        <div className="space-y-4">
          <div>
            <h3 className="text-lg font-semibold text-gray-800 dark:text-white/90">
              Series Performance
            </h3>
            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Leading batsmen, bowlers and fielders based on completed
              matches in {series.name}.
            </p>
          </div>

          <div className="grid grid-cols-1 gap-5 xl:grid-cols-3">
            <SeriesLeaderboardCard
              title="Top 5 Batsmen"
              metricLabel="Runs"
              items={topBatsmen}
            />

            <SeriesLeaderboardCard
              title="Top 5 Bowlers"
              metricLabel="Wickets"
              items={topBowlers}
            />

            <SeriesLeaderboardCard
              title="Top 5 Fielders"
              metricLabel="Dismissals"
              items={topFielders}
            />
          </div>
        </div>
        <div className="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
            <h3 className="font-semibold text-gray-800 dark:text-white/90">
              Points Table
            </h3>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Win: 2 points · Abandoned, tied or no-result: 1 point per team
            </p>
          </div>
          {withdrawMessage && (
            <div className="mx-5 mt-4 rounded-lg bg-green-50 px-4 py-3 text-sm text-green-700 dark:bg-green-500/10 dark:text-green-400">
              {withdrawMessage}
            </div>
          )}

          {withdrawError && (
            <div className="mx-5 mt-4 rounded-lg bg-red-50 px-4 py-3 text-sm text-red-700 dark:bg-red-500/10 dark:text-red-400">
              {withdrawError}
            </div>
          )}
          {standings.length === 0 ? (
            <div className="p-8 text-center text-sm text-gray-500 dark:text-gray-400">
              Add participating teams to display the points table.
            </div>
          ) : (
            <div className="max-w-full overflow-x-auto">
              <table className="min-w-full divide-y divide-gray-100 dark:divide-gray-800">
                <thead className="bg-gray-50 dark:bg-white/[0.03]">
                  <tr>
                    {["Team", "P", "W", "L", "NR", "Pts"].map((heading) => (
                      <th
                        key={heading}
                        className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400"
                      >
                        {heading}
                      </th>
                    ))}
                    {canEditSeries && (
                      <th className="cricklocal-no-print px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-gray-500 dark:text-gray-400">
                        Action
                      </th>
                    )}
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                  {standings.map((standing, index) => (
                    <tr key={standing.teamId}>
                      <td className="whitespace-nowrap px-4 py-3 text-sm font-medium text-gray-800 dark:text-white/90">
                        <span className="mr-2 text-xs text-gray-400">{index + 1}.</span>
                        {standing.teamName}
                      </td>
                      <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{standing.played}</td>
                      <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{standing.won}</td>
                      <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{standing.lost}</td>
                      <td className="px-4 py-3 text-sm text-gray-600 dark:text-gray-300">{standing.noResults}</td>
                      <td className="px-4 py-3 text-sm font-bold text-gray-900 dark:text-white">{standing.points}</td>
                      {canEditSeries && (
                      <td className="cricklocal-no-print whitespace-nowrap px-4 py-3">
                        {series.status !== "COMPLETED" &&
                        series.status !== "CANCELLED" &&
                        !matches.some(
                          (match) =>
                            match.teams.some(
                              (team) => team.teamId === standing.teamId
                            ) &&
                            match.status !== "SCHEDULED"
                        ) ? (
                          <button
                            type="button"
                            onClick={() =>
                              handleWithdrawTeam(standing.teamId, standing.teamName)
                            }
                            disabled={withdrawingTeamId !== null}
                            className="rounded-lg border border-red-300 px-3 py-1.5 text-xs font-medium text-red-600 hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-red-800 dark:text-red-400 dark:hover:bg-red-500/10"
                          >
                            {withdrawingTeamId === standing.teamId
                              ? "Withdrawing..."
                              : "Withdraw"}
                          </button>
                        ) : (
                          <span className="text-xs text-gray-400">
                            Not eligible
                          </span>
                        )}
                      </td>
                    )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {upcomingMatches > 0 && (
          <p className="text-xs text-gray-500 dark:text-gray-400">
            The {upcomingMatches} scheduled fixture{upcomingMatches === 1 ? "" : "s"} will also appear in Dashboard → Upcoming Matches.
          </p>
        )}
      </div>
    </>
  );
}
