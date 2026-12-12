import { usePermissions } from "../context/PermissionContext";
import { FormEvent, useEffect, useState } from "react";
import { Link, useLocation } from "react-router";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import Badge from "../components/ui/badge/Badge";
import { Modal } from "../components/ui/modal";
import {
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableRow,
} from "../components/ui/table";
import {
  createMatch,
  getMatches,
  abandonMatch,
  updateMatch,
  deleteMatch,
} from "../api/matchesApi";
import { getSeries } from "../api/seriesApi";
import { getTeams } from "../api/teamsApi";
import type {
  MatchResponse,
  SeriesResponse,
  TeamResponse,
} from "../api/types";

function formatDateTime(dateValue: string | null) {
  if (!dateValue) {
    return "—";
  }

  const date = new Date(dateValue);

  if (Number.isNaN(date.getTime())) {
    return "—";
  }

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

function toDateTimeLocal(value: string | null | undefined): string {
  if (!value) return "";

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return "";

  return new Date(
    date.getTime() - date.getTimezoneOffset() * 60000,
  )
    .toISOString()
    .slice(0, 16);
}

function getStatusBadgeColor(
  status: MatchResponse["status"],
): "success" | "warning" | "error" | "info" {
  switch (status) {
    case "LIVE":
      return "success";
    case "COMPLETED":
      return "info";
    case "ABANDONED":
      return "error";
    default:
      return "warning";
  }
}

function getTeamName(
  match: MatchResponse,
  side: "TEAM_A" | "TEAM_B",
) {
  return (
    match.teams.find((team) => team.side === side)?.shortName ??
    match.teams.find((team) => team.side === side)?.teamName ??
    "—"
  );
}

export default function Matches() {
  const { hasPermission, loading: permissionsLoading } = usePermissions();

  const canViewMatches = hasPermission("MATCHES", "VIEW");
  const canCreateMatches = hasPermission("MATCHES", "CREATE");
  const canEditMatches = hasPermission("MATCHES", "EDIT");

  const canViewTeams = hasPermission("TEAMS", "VIEW");
  const canViewSeries = hasPermission("SERIES", "VIEW");

  // The Manage page currently loads data from all these modules.
  const canOpenMatchPreparation =
    canViewMatches &&
    hasPermission("MATCH_PREPARATION", "VIEW") &&
    hasPermission("PLAYERS", "VIEW");

  const canCreateMatch = canCreateMatches && canViewTeams;
  const canDeleteMatches = hasPermission("MATCHES", "DELETE");
  const location = useLocation();

  const requestedStatus = new URLSearchParams(
    location.search,
  ).get("status");

  const [matches, setMatches] = useState<MatchResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const activeStatusFilter = (
    ["SCHEDULED", "LIVE", "COMPLETED", "ABANDONED"] as const
  ).find((status) => status === requestedStatus) ?? null;

  const visibleMatches = activeStatusFilter
    ? matches.filter(
        (match) => match.status === activeStatusFilter,
      )
    : matches;
  
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState("");

  const [editingMatch, setEditingMatch] =
    useState<MatchResponse | null>(null);

  const [selectedMatchToDelete, setSelectedMatchToDelete] =
    useState<MatchResponse | null>(null);

  const [isDeleteOpen, setIsDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");

  const [teams, setTeams] = useState<TeamResponse[]>([]);
  const [series, setSeries] = useState<SeriesResponse[]>([]);
  const [referenceDataLoading, setReferenceDataLoading] = useState(false);
  const [referenceDataError, setReferenceDataError] = useState("");
  const [isAbandonOpen, setIsAbandonOpen] = useState(false);

  const [selectedMatchToAbandon, setSelectedMatchToAbandon] =
    useState<MatchResponse | null>(null);

  const [abandonReason, setAbandonReason] = useState("");
  const [abandoning, setAbandoning] = useState(false);
  const [abandonError, setAbandonError] = useState("");

  const [form, setForm] = useState({
    name: "",
    format: "T20",
    totalOvers: "20",
    maxPlayersPerTeam: "11",
    scheduledAt: "",
    venue: "",
    teamAId: "",
    teamBId: "",
    seriesId: "",
    matchNumber: "",
  });

  async function loadMatches() {
    try {
      setLoading(true);
      setError("");

      const response = await getMatches();
      setMatches(response);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Unable to load matches.",
      );
    } finally {
      setLoading(false);
    }
  }

  async function loadReferenceData() {
    try {
      setReferenceDataLoading(true);
      setReferenceDataError("");

      const [teamsResponse, seriesResponse] = await Promise.all([
        getTeams(),
        canViewSeries ? getSeries() : Promise.resolve([] as SeriesResponse[]),
      ]);

      setTeams(teamsResponse);
      setSeries(seriesResponse);
    } catch (err) {
      setReferenceDataError(
        err instanceof Error
          ? err.message
          : "Unable to load teams and series.",
      );
    } finally {
      setReferenceDataLoading(false);
    }
  }

  useEffect(() => {
    if (permissionsLoading) {
      setLoading(true);
      return;
    }

    if (!canViewMatches) {
      setMatches([]);
      setError("You do not have permission to view matches.");
      setLoading(false);
      return;
    }

    void loadMatches();
  }, [permissionsLoading, canViewMatches]);

  function openCreateModal() {
    setEditingMatch(null);
    setCreateError("");
    setReferenceDataError("");

    setForm({
      name: "",
      format: "T20",
      totalOvers: "20",
      maxPlayersPerTeam: "11",
      scheduledAt: "",
      venue: "",
      teamAId: "",
      teamBId: "",
      seriesId: "",
      matchNumber: "",
    });

    setIsCreateOpen(true);
    void loadReferenceData();
  }

  function openEditModal(match: MatchResponse) {
    if (match.status !== "SCHEDULED") return;

    setEditingMatch(match);
    setCreateError("");
    setReferenceDataError("");

    const teamA = match.teams.find(
      (team) => team.side === "TEAM_A",
    );

    const teamB = match.teams.find(
      (team) => team.side === "TEAM_B",
    );

    setForm({
      name: match.name,
      format: match.format,
      totalOvers: String(match.totalOvers),
      maxPlayersPerTeam: String(match.maxPlayersPerTeam),
      scheduledAt: toDateTimeLocal(match.scheduledAt),
      venue: match.venue ?? "",
      teamAId: teamA ? String(teamA.teamId) : "",
      teamBId: teamB ? String(teamB.teamId) : "",
      seriesId: match.seriesId ? String(match.seriesId) : "",
      matchNumber: match.matchNumber
        ? String(match.matchNumber)
        : "",
    });

    setIsCreateOpen(true);
    void loadReferenceData();
  }

  function openDeleteModal(match: MatchResponse) {
    if (match.status !== "SCHEDULED") return;

    setSelectedMatchToDelete(match);
    setDeleteError("");
    setIsDeleteOpen(true);
  }

  function closeDeleteModal() {
    if (deleting) return;

    setIsDeleteOpen(false);
    setSelectedMatchToDelete(null);
    setDeleteError("");
  }

  async function handleDeleteMatch() {
    if (!selectedMatchToDelete) return;

    try {
      setDeleting(true);
      setDeleteError("");

      await deleteMatch(selectedMatchToDelete.id);

      setIsDeleteOpen(false);
      setSelectedMatchToDelete(null);

      await loadMatches();

    } catch (err) {
      setDeleteError(
        err instanceof Error
          ? err.message
          : "Unable to delete match.",
      );
    } finally {
      setDeleting(false);
    }
  }

  function closeCreateModal() {
    if (creating) {
      return;
    }

    setIsCreateOpen(false);
    setCreateError("");
    setReferenceDataError("");
    setEditingMatch(null);
  }

  function openAbandonModal(match: MatchResponse) {
  setSelectedMatchToAbandon(match);
  setAbandonReason("");
  setAbandonError("");
  setIsAbandonOpen(true);
}

function closeAbandonModal() {
  if (abandoning) return;

  setIsAbandonOpen(false);
  setSelectedMatchToAbandon(null);
  setAbandonReason("");
  setAbandonError("");
}

async function handleAbandonMatch(
    event: FormEvent<HTMLFormElement>
  ) {
    event.preventDefault();

    if (!selectedMatchToAbandon) return;

    const reason = abandonReason.trim();

    if (reason.length < 10) {
      setAbandonError(
        "Please provide a proper explanation of at least 10 characters."
      );
      return;
    }

    try {
      setAbandoning(true);
      setAbandonError("");

      await abandonMatch(
        selectedMatchToAbandon.id,
        reason
      );

      setIsAbandonOpen(false);
      setSelectedMatchToAbandon(null);
      setAbandonReason("");

      await loadMatches();
    } catch (err) {
      setAbandonError(
        err instanceof Error
          ? err.message
          : "Unable to abandon match."
      );
    } finally {
      setAbandoning(false);
    }
  }

  function handleFormChange(
    field: keyof typeof form,
    value: string,
  ) {
    setForm((current) => ({
      ...current,
      [field]: value,
    }));
  }

  async function handleSaveMatch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    setCreateError("");

    if (!form.name.trim()) {
      setCreateError("Match name is required.");
      return;
    }

    if (!form.teamAId || !form.teamBId) {
      setCreateError("Both Team A and Team B are required.");
      return;
    }

    if (form.teamAId === form.teamBId) {
      setCreateError("Team A and Team B must be different.");
      return;
    }

    if (!form.scheduledAt) {
      setCreateError("Scheduled date and time are required.");
      return;
    }

    const totalOvers = Number(form.totalOvers);
    const maxPlayersPerTeam = Number(form.maxPlayersPerTeam);

    if (!Number.isInteger(totalOvers) || totalOvers < 1) {
      setCreateError("Total overs must be at least 1.");
      return;
    }

    if (!Number.isInteger(maxPlayersPerTeam) ||
        maxPlayersPerTeam < 1) {
      setCreateError("Max players per team must be at least 1.");
      return;
    }

    try {
      setCreating(true);

      const scheduledAt = new Date(form.scheduledAt);

      if (Number.isNaN(scheduledAt.getTime())) {
        setCreateError("Scheduled date and time is invalid.");
        return;
      }

      const request = {
        name: form.name.trim(),
        format: form.format,
        totalOvers,
        maxPlayersPerTeam,
        scheduledAt: scheduledAt.toISOString(),
        venue: form.venue.trim() || undefined,
        teamAId: Number(form.teamAId),
        teamBId: Number(form.teamBId),
        seriesId: form.seriesId
          ? Number(form.seriesId)
          : undefined,
        matchNumber: form.matchNumber
          ? Number(form.matchNumber)
          : undefined,
      };

      if (editingMatch) {
        await updateMatch(editingMatch.id, request);
      } else {
        await createMatch(request);
      }

      setIsCreateOpen(false);
      setEditingMatch(null);
      setCreateError("");

      await loadMatches();

    } catch (err) {
      setCreateError(
        err instanceof Error
          ? err.message
          : editingMatch
            ? "Unable to update match."
            : "Unable to create match.",
      );
    } finally {
      setCreating(false);
    }
  }

  return (
    <>
      <PageMeta
        title="Matches | CricketLocal"
        description="Create, schedule, and manage CricketLocal matches."
      />

      <PageBreadcrumb pageTitle="Matches" />

      <div className="space-y-6">
        <div className="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 border-b border-gray-100 px-5 py-5 sm:flex-row sm:items-center sm:justify-between dark:border-gray-800">
            <div>
              <h3 className="font-semibold text-gray-800 dark:text-white/90">
                CricketLocal Matches
              </h3>

              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Create, schedule, and manage cricket matches.
              </p>
            </div>

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
              <div className="text-sm text-gray-500 dark:text-gray-400 sm:mr-2">
                {loading
                  ? "Loading..."
                  : `${visibleMatches.length} match${
                      visibleMatches.length === 1 ? "" : "es"
                    }`}
              </div>
              {canCreateMatch && (
              <button
                type="button"
                onClick={openCreateModal}
                className="inline-flex items-center justify-center rounded-lg bg-brand-500 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-brand-600"
              >
                + Create Match
              </button>
              )}
            </div>
          </div>

          {loading && (
            <div className="p-6 text-center text-sm text-gray-500 dark:text-gray-400">
              Loading matches...
            </div>
          )}

          {!loading && error && (
            <div className="p-6">
              <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                {error}
              </div>
            </div>
          )}

          {!loading && !error && visibleMatches.length === 0 && (
            <div className="p-8 text-center">
              <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
                No matches found.
              </p>
          {!loading &&
              !error &&
              matches.length > 0 &&
              visibleMatches.length === 0 && (
                <div className="p-8 text-center">
                  <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
                    No {activeStatusFilter?.toLowerCase()} matches found.
                  </p>

                  <Link
                    to="/matches"
                    className="mt-4 inline-flex rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600"
                  >
                    View All Matches
                  </Link>
                </div>
            )}
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                Create your first CricketLocal match to get started.
              </p>

              {canCreateMatch && (
              <button
                type="button"
                onClick={openCreateModal}
                className="mt-4 inline-flex items-center justify-center rounded-lg bg-brand-500 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-brand-600"
              >
                + Create Match
              </button>
              )}
            </div>
          )}

          {!loading && !error && matches.length > 0 && (
            <div className="max-w-full overflow-x-auto">
              <Table>
                <TableHeader className="border-b border-gray-100 dark:border-white/[0.05]">
                  <TableRow>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Match
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Teams
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Format
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Series
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Scheduled
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Venue
                    </TableCell>

                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Status
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-4 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Actions
                    </TableCell>
                  </TableRow>
                </TableHeader>
                <TableBody className="divide-y divide-gray-100 dark:divide-white/[0.05]">
                  {visibleMatches.map((match) => (
                    <TableRow key={match.id}>
                      <TableCell className="px-5 py-4 text-start sm:px-6">
                        <div>
                          <span className="block font-medium text-gray-800 text-theme-sm dark:text-white/90">
                            {match.name}
                          </span>

                          <span className="mt-1 block text-xs text-gray-500 dark:text-gray-400">
                            {match.matchNumber
                              ? `Match #${match.matchNumber}`
                              : `Match #${match.id}`}
                          </span>
                        </div>
                      </TableCell>
                      <TableCell className="px-4 py-3 text-start text-gray-700 text-theme-sm dark:text-gray-300">
                        <div className="whitespace-nowrap">
                          <span className="font-medium">
                            {getTeamName(match, "TEAM_A")}
                          </span>

                          <span className="mx-2 text-gray-400">
                            vs
                          </span>

                          <span className="font-medium">
                            {getTeamName(match, "TEAM_B")}
                          </span>
                        </div>
                      </TableCell>

                      <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                        <div>
                          <span className="block">
                            {match.format}
                          </span>

                          <span className="mt-1 block text-xs text-gray-400 dark:text-gray-500">
                            {match.totalOvers} overs ·{" "}
                            {match.maxPlayersPerTeam} players
                          </span>
                        </div>
                      </TableCell>

                      <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                        {match.seriesName ?? "Standalone"}
                      </TableCell>

                      <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                        {formatDateTime(match.scheduledAt)}
                      </TableCell>

                      <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                        {match.venue ?? "—"}
                      </TableCell>

                      <TableCell className="px-4 py-3 text-start">
                        <div className="flex flex-col items-start gap-2">
                          <Badge
                            size="sm"
                            color={getStatusBadgeColor(match.status)}
                          >
                            {match.status}
                          </Badge>

                          {match.status === "ABANDONED" && match.abandonmentReason && (
                            <p
                              className="max-w-[260px] text-xs text-gray-500 dark:text-gray-400"
                              title={match.abandonmentReason}
                            >
                              Reason: {match.abandonmentReason}
                            </p>
                          )}
                        </div>
                      </TableCell>
                     <TableCell className="px-4 py-4 text-start">
                      <div className="flex flex-wrap items-center gap-2">
                        {canOpenMatchPreparation && (
                          <Link
                            to={`/matches/${match.id}`}
                            className="inline-flex items-center justify-center rounded-lg border border-gray-300 px-3 py-2 text-xs font-medium text-gray-700 transition hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
                          >
                            Manage
                          </Link>
                        )}
                        {canEditMatches && match.status === "SCHEDULED" && (
                          <button
                            type="button"
                            onClick={() => openEditModal(match)}
                            className="inline-flex items-center justify-center rounded-lg border border-brand-500 px-3 py-2 text-xs font-medium text-brand-600 transition hover:bg-brand-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
                          >
                            Edit
                          </button>
                        )}
                        {canDeleteMatches && match.status === "SCHEDULED" && (
                          <button
                            type="button"
                            onClick={() => openDeleteModal(match)}
                            className="inline-flex items-center justify-center rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 dark:text-error-400 dark:hover:bg-error-500/10"
                          >
                            Delete
                          </button>
                        )}
                        <Modal
                          isOpen={isDeleteOpen}
                          onClose={closeDeleteModal}
                          className="max-w-[500px] p-5 sm:p-8"
                        >
                          <div className="space-y-5">
                            <div>
                              <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
                                Delete Match
                              </h3>

                              <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
                                Are you sure you want to delete this scheduled match?
                                This action cannot be undone.
                              </p>

                              {selectedMatchToDelete && (
                                <div className="mt-4 rounded-lg bg-gray-50 p-4 dark:bg-white/[0.03]">
                                  <p className="font-medium text-gray-800 dark:text-white/90">
                                    {selectedMatchToDelete.name}
                                  </p>

                                  <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                                    {getTeamName(selectedMatchToDelete, "TEAM_A")}
                                    {" vs "}
                                    {getTeamName(selectedMatchToDelete, "TEAM_B")}
                                  </p>

                                  <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                                    {formatDateTime(selectedMatchToDelete.scheduledAt)}
                                  </p>
                                </div>
                              )}
                            </div>

                            {deleteError && (
                              <div className="rounded-lg border border-error-200 bg-error-50 p-3 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                                {deleteError}
                              </div>
                            )}

                            <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                              <button
                                type="button"
                                onClick={closeDeleteModal}
                                disabled={deleting}
                                className="rounded-lg border border-gray-300 px-5 py-2.5 text-sm font-medium text-gray-700 dark:border-gray-700 dark:text-gray-300"
                              >
                                Cancel
                              </button>

                              <button
                                type="button"
                                onClick={handleDeleteMatch}
                                disabled={deleting}
                                className="rounded-lg bg-error-500 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-error-600 disabled:cursor-not-allowed disabled:opacity-50"
                              >
                                {deleting ? "Deleting..." : "Confirm Delete"}
                              </button>
                            </div>
                          </div>
                        </Modal>
                        {canEditMatches &&
                          (match.status === "SCHEDULED" || match.status === "LIVE") && (
                            <button
                              type="button"
                              onClick={() => openAbandonModal(match)}
                              className="inline-flex items-center justify-center rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 dark:text-error-400 dark:hover:bg-error-500/10"
                            >
                              Abandon Match
                            </button>
                          )}
                      </div>
                    </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </div>
      </div>
      <Modal
        isOpen={isCreateOpen}
        onClose={closeCreateModal}
        className="max-w-3xl"
      >
        <form
          onSubmit={handleSaveMatch}
          className="flex max-h-[85vh] flex-col"
        >
          <div className="border-b border-gray-100 px-5 py-4 dark:border-gray-800 sm:px-6">
            <h4 className="text-lg font-semibold text-gray-800 dark:text-white/90">
              {editingMatch ? "Edit Match" : "Create Match"}
            </h4>

            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              {editingMatch
                ? "Update the scheduled match details."
                : "Schedule a new CricketLocal match."}
            </p>
          </div>

          <div className="flex-1 overflow-y-auto px-5 py-5 sm:px-6">
            {referenceDataLoading && (
              <div className="mb-4 rounded-lg border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-700 dark:border-blue-500/20 dark:bg-blue-500/10 dark:text-blue-400">
                Loading teams and series...
              </div>
            )}

            {referenceDataError && (
              <div className="mb-4 rounded-lg border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                {referenceDataError}
              </div>
            )}

            {createError && (
              <div className="mb-4 rounded-lg border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                {createError}
              </div>
            )}

            <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
              <div className="md:col-span-2">
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Match Name <span className="text-error-500">*</span>
                </label>

                <input
                  type="text"
                  value={form.name}
                  onChange={(event) =>
                    handleFormChange("name", event.target.value)
                  }
                  placeholder="e.g. CMR Strikers vs CMR Royals"
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:placeholder:text-gray-500"
                  disabled={creating}
                  required
                />
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Format <span className="text-error-500">*</span>
                </label>

                <select
                  value={form.format}
                  onChange={(event) =>
                    handleFormChange("format", event.target.value)
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating}
                  required
                >
                  <option value="T10">T10</option>
                  <option value="T20">T20</option>
                  <option value="T20_BLITZ">T20 Blitz</option>
                  <option value="ODI">ODI</option>
                  <option value="TEST">Test</option>
                  <option value="CUSTOM">Custom</option>
                </select>
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Total Overs <span className="text-error-500">*</span>
                </label>

                <input
                  type="number"
                  min="1"
                  value={form.totalOvers}
                  onChange={(event) =>
                    handleFormChange(
                      "totalOvers",
                      event.target.value,
                    )
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating}
                  required
                />
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Max Players / Team{" "}
                  <span className="text-error-500">*</span>
                </label>

                <input
                  type="number"
                  min="1"
                  value={form.maxPlayersPerTeam}
                  onChange={(event) =>
                    handleFormChange(
                      "maxPlayersPerTeam",
                      event.target.value,
                    )
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating}
                  required
                />
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Scheduled At <span className="text-error-500">*</span>
                </label>

                <input
                  type="datetime-local"
                  value={form.scheduledAt}
                  onChange={(event) =>
                    handleFormChange(
                      "scheduledAt",
                      event.target.value,
                    )
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating}
                  required
                />
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Venue
                </label>

                <input
                  type="text"
                  value={form.venue}
                  onChange={(event) =>
                    handleFormChange("venue", event.target.value)
                  }
                  placeholder="e.g. CMR Cricket Ground"
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:placeholder:text-gray-500"
                  disabled={creating}
                />
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Team A <span className="text-error-500">*</span>
                </label>

                <select
                  value={form.teamAId}
                  onChange={(event) =>
                    handleFormChange("teamAId", event.target.value)
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating || referenceDataLoading}
                  required
                >
                  <option value="">Select Team A</option>

                  {teams.map((team) => (
                    <option key={team.id} value={team.id}>
                      {team.shortName
                        ? `${team.shortName} — ${team.name}`
                        : team.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Team B <span className="text-error-500">*</span>
                </label>

                <select
                  value={form.teamBId}
                  onChange={(event) =>
                    handleFormChange("teamBId", event.target.value)
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating || referenceDataLoading}
                  required
                >
                  <option value="">Select Team B</option>

                  {teams.map((team) => (
                    <option key={team.id} value={team.id}>
                      {team.shortName
                        ? `${team.shortName} — ${team.name}`
                        : team.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Series
                </label>

                <select
                  value={form.seriesId}
                  onChange={(event) =>
                    handleFormChange(
                      "seriesId",
                      event.target.value,
                    )
                  }
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                  disabled={creating || referenceDataLoading}
                >
                  <option value="">Standalone Match</option>

                  {series.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Match Number
                </label>

                <input
                  type="number"
                  min="1"
                  value={form.matchNumber}
                  onChange={(event) =>
                    handleFormChange(
                      "matchNumber",
                      event.target.value,
                    )
                  }
                  placeholder="Optional"
                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:placeholder:text-gray-500"
                  disabled={creating}
                />
              </div>
            </div>
          </div>

          <div className="flex flex-col-reverse gap-3 border-t border-gray-100 px-5 py-4 sm:flex-row sm:justify-end dark:border-gray-800 sm:px-6">
            <button
              type="button"
              onClick={closeCreateModal}
              disabled={creating}
              className="inline-flex h-11 items-center justify-center rounded-lg border border-gray-300 px-5 text-sm font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={creating || referenceDataLoading}
              className="inline-flex h-11 items-center justify-center rounded-lg bg-brand-500 px-5 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {creating
                ? editingMatch
                  ? "Saving Changes..."
                  : "Creating..."
                : editingMatch
                  ? "Save Changes"
                  : "Create Match"}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={isAbandonOpen}
        onClose={closeAbandonModal}
        className="max-w-[640px] p-5 sm:p-8"
      >
        <form onSubmit={handleAbandonMatch} className="space-y-5">

          <div>
            <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
              Abandon Match
            </h3>

            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Provide a proper explanation for changing the match status to ABANDONED.
            </p>

            {selectedMatchToAbandon && (
              <div className="mt-4 rounded-lg bg-gray-50 p-3 dark:bg-white/[0.03]">
                <p className="font-medium text-gray-800 dark:text-white/90">
                  {selectedMatchToAbandon.name}
                </p>
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                  Match #{selectedMatchToAbandon.id}
                </p>
              </div>
            )}
          </div>

          <div>
            <label
              htmlFor="abandon-reason"
              className="mb-2 block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              Explanation for abandoning the match *
            </label>

            <textarea
              id="abandon-reason"
              value={abandonReason}
              onChange={(event) => setAbandonReason(event.target.value)}
              placeholder="Example: Match abandoned due to heavy rainfall and unsafe ground conditions..."
              rows={5}
              minLength={10}
              maxLength={1000}
              required
              disabled={abandoning}
              className="w-full rounded-lg border border-gray-300 bg-transparent p-3 text-sm text-gray-800 outline-none transition focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
            />

            <div className="mt-1 flex justify-between">
              <p className="text-xs text-gray-500 dark:text-gray-400">
                Minimum 10 characters. Maximum 1000.
              </p>
              <p className="text-xs text-gray-500 dark:text-gray-400">
                {abandonReason.length}/1000
              </p>
            </div>
          </div>

          {abandonError && (
            <div className="rounded-lg border border-error-200 bg-error-50 p-3 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
              {abandonError}
            </div>
          )}

          <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={closeAbandonModal}
              disabled={abandoning}
              className="rounded-lg border border-gray-300 px-5 py-2.5 text-sm font-medium text-gray-700 dark:border-gray-700 dark:text-gray-300"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={abandoning || abandonReason.trim().length < 10}
              className="rounded-lg bg-error-500 px-5 py-2.5 text-sm font-medium text-white transition hover:bg-error-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {abandoning ? "Abandoning..." : "Confirm Abandonment"}
            </button>
          </div>

        </form>
      </Modal>
    </>
  );
}