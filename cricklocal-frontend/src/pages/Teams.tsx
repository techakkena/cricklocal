import { usePermissions } from "../context/PermissionContext";
import { useAuth } from "../context/AuthContext";
import { FormEvent, useEffect, useRef, useState } from "react";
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
  createTeam,
  updateTeam,
  deactivateTeam,
  activateTeam,
  getTeams,
  getTeamPlayers,
  getTeamCaptain,
  getPublicRosterAccess,
  generatePublicRosterAccess,
  revokePublicRosterAccess,
  addPlayerToTeam,
  updateTeamPlayer,
  removePlayerFromTeam,
  removeAllPlayersFromTeam,
  setTeamCaptain,
  importTeamsExcel,
  validateTeamExcel,
  type TeamImportResponse,
  type TeamRosterPlayerResponse,
  type TeamCaptainResponse,
  type PublicRosterAccessResponse,
} from "../api/teamsApi";
import { getPlayers } from "../api/playersApi";
import type { PlayerResponse, TeamResponse } from "../api/types";

function formatCreatedDate(createdAt: string) {
  const date = new Date(createdAt);

  if (Number.isNaN(date.getTime())) {
    return "—";
  }

  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  }).format(date);
}

export default function Teams() {
  const { user } = useAuth();
  const {
    hasPermission,
    loading: permissionsLoading,
  } = usePermissions();
  
  const canViewTeams = hasPermission("TEAMS", "VIEW");
  const canCreateTeam = hasPermission("TEAMS", "CREATE");
  const canEditTeam = hasPermission("TEAMS", "EDIT");
  const canSharePublicRoster =
    canEditTeam && (user?.role === "ADMIN" || user?.role === "SUPER_ADMIN");
  const canDeleteTeam = hasPermission("TEAMS", "DELETE");
  const [teams, setTeams] = useState<TeamResponse[]>([]);
  const [publicRosterAccess, setPublicRosterAccess] =
    useState<PublicRosterAccessResponse | null>(null);
  const [publicRosterAccessLoading, setPublicRosterAccessLoading] =
    useState(true);
  const [publicRosterWorking, setPublicRosterWorking] = useState(false);
  const [publicRosterError, setPublicRosterError] = useState("");
  const [publicRosterMessage, setPublicRosterMessage] = useState("");

  const [editingTeam, setEditingTeam] = useState<TeamResponse | null>(null);
  const [deactivatingTeamId, setDeactivatingTeamId] = useState<number | null>(null);
  const [activatingTeamId, setActivatingTeamId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState("");

  const [isImportOpen, setIsImportOpen] = useState(false);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [validating, setValidating] = useState(false);
  const [importing, setImporting] = useState(false);
  const [importError, setImportError] = useState("");
  const [validation, setValidation] = useState<TeamImportResponse | null>(
    null,
  );

  const [isPlayersOpen, setIsPlayersOpen] = useState(false);
  const [selectedTeam, setSelectedTeam] = useState<TeamResponse | null>(null);
  const [teamPlayers, setTeamPlayers] = useState<TeamRosterPlayerResponse[]>([]);
  const [allPlayers, setAllPlayers] = useState<PlayerResponse[]>([]);
  const [playersLoading, setPlayersLoading] = useState(false);
  const [refreshingRoster, setRefreshingRoster] = useState(false);
  const [playersError, setPlayersError] = useState("");
  const [addingPlayer, setAddingPlayer] = useState(false);
  const [settingCaptain, setSettingCaptain] = useState(false);
  const [removingPlayerId, setRemovingPlayerId] = useState<number | null>(null);
  const [removingAllPlayers, setRemovingAllPlayers] = useState(false);
  const [playerActionError, setPlayerActionError] = useState("");
  const [selectedPlayerId, setSelectedPlayerId] = useState("");
  const [jerseyNumber, setJerseyNumber] = useState("");
  const [editingRosterPlayer, setEditingRosterPlayer] = useState<TeamRosterPlayerResponse | null>(null);
  const [editedJerseyNumber, setEditedJerseyNumber] = useState("");
  const [updatingJersey, setUpdatingJersey] = useState(false);
  const [captain, setCaptain] = useState<TeamCaptainResponse | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [form, setForm] = useState({
    name: "",
    shortName: "",
    city: "",
  });

  async function loadTeams() {
    try {
      setLoading(true);
      setError("");

      const response = await getTeams();
      setTeams(response);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Unable to load teams.",
      );
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (permissionsLoading) {
      return;
    }

    let cancelled = false;

    async function loadInitialTeams() {
      if (!canViewTeams) {
        setLoading(false);
        setPublicRosterAccessLoading(false);
        setError("You do not have permission to view Teams.");
        return;
      }

      try {
        setLoading(true);
        setError("");

        const response = await getTeams();

        if (!cancelled) {
          setTeams(response);
        }

        if (canSharePublicRoster) {
          try {
            const access = await getPublicRosterAccess();
            if (!cancelled) {
              setPublicRosterAccess(access);
            }
          } catch (accessError) {
            if (!cancelled) {
              setPublicRosterError(
                accessError instanceof Error
                  ? accessError.message
                  : "Unable to load public roster sharing settings.",
              );
            }
          }
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : "Unable to load teams."
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
          setPublicRosterAccessLoading(false);
        }
      }
    }

    void loadInitialTeams();

    return () => {
      cancelled = true;
    };
  }, [permissionsLoading, canViewTeams, canSharePublicRoster]);

  async function openPlayersModal(team: TeamResponse) {
    try {
      setSelectedTeam(team);
      setIsPlayersOpen(true);
      setPlayersLoading(true);
      setPlayersError("");
      setPlayerActionError("");
      setSelectedPlayerId("");
      setJerseyNumber("");

      const [roster, players] = await Promise.all([
        getTeamPlayers(team.id),
        getPlayers(),
      ]);

      setTeamPlayers(roster);
      setAllPlayers(players);

      try {
        const currentCaptain = await getTeamCaptain(team.id);
        setCaptain(currentCaptain);
      } catch (err) {
        const message =
          err instanceof Error ? err.message : "";

        if (message === "Team captain is not assigned") {
          setCaptain(null);
        } else {
          throw err;
        }
      }
    } catch (err) {
      setPlayersError(
        err instanceof Error
          ? err.message
          : "Unable to load team players.",
      );
    } finally {
      setPlayersLoading(false);
    }
  }

  function closePlayersModal() {
    if (playersLoading || addingPlayer || settingCaptain || updatingJersey || removingAllPlayers) {
      return;
    }

    setIsPlayersOpen(false);
    setSelectedTeam(null);
    setTeamPlayers([]);
    setPlayersError("");
    setPlayerActionError("");
    setSelectedPlayerId("");
    setJerseyNumber("");
    setCaptain(null);
  }

  async function refreshRoster() {
    if (!selectedTeam || refreshingRoster) {
      return;
    }

    try {
      setRefreshingRoster(true);
      setPlayerActionError("");

      const roster = await getTeamPlayers(selectedTeam.id);
      setTeamPlayers(roster);

      if (captain) {
        const captainStillActive = roster.some(
          (player) =>
            player.playerId === captain.playerId && player.active,
        );

        if (!captainStillActive) {
          setCaptain(null);
        }
      }
    } catch (err) {
      setPlayerActionError(
        err instanceof Error ? err.message : "Unable to refresh team players.",
      );
    } finally {
      setRefreshingRoster(false);
    }
  }

  async function handleAddPlayerToTeam() {
    if (!selectedTeam || !selectedPlayerId) {
      setPlayerActionError("Please select a player.");
      return;
    }

    if (jerseyNumber.trim() === "") {
      setPlayerActionError("Please enter a jersey number.");
      return;
    }

    const number = Number(jerseyNumber);

    if (!Number.isInteger(number) || number < 0 || number > 99) {
      setPlayerActionError(
        "Jersey number must be a whole number from 0 to 99.",
      );
      return;
    }

    try {
      setAddingPlayer(true);
      setPlayerActionError("");

      await addPlayerToTeam(selectedTeam.id, Number(selectedPlayerId), {
        jerseyNumber: number,
      });

      await refreshRoster();

      setSelectedPlayerId("");
      setJerseyNumber("");
    } catch (err) {
        const message =
          err instanceof Error
            ? err.message
            : "Unable to add player to team.";

        setPlayerActionError(message);

        if (
          message.includes("Jersey number is already assigned") ||
          message.toLowerCase().includes("scheduled") ||
          message.toLowerCase().includes("active series") ||
          message.toLowerCase().includes("already registered")
        ) {
          window.alert(message);
        }
      } finally {
      setAddingPlayer(false);
    }
  }

  async function handleSetCaptain(playerId: number) {
    if (!selectedTeam) {
      return;
    }

    try {
      setSettingCaptain(true);
      setPlayerActionError("");

      const response = await setTeamCaptain(selectedTeam.id, playerId);

      setCaptain(response);
      await refreshRoster();
    } catch (err) {
      setPlayerActionError(
        err instanceof Error ? err.message : "Unable to set team captain.",
      );
    } finally {
      setSettingCaptain(false);
    }
  }

  async function handleRemovePlayer(playerId: number, displayName: string) {
      if (!selectedTeam) {
        return;
      }

      const confirmed = window.confirm(
        `Remove ${displayName} from ${selectedTeam.name}?`,
      );

      if (!confirmed) {
        return;
      }

      try {
        setRemovingPlayerId(playerId);
        setPlayerActionError("");

        await removePlayerFromTeam(selectedTeam.id, playerId);

        if (captain?.playerId === playerId) {
          setCaptain(null);
        }

        await refreshRoster();
      } catch (err) {
        const message = err instanceof Error
          ? err.message
          : "Unable to remove player from team.";

        setPlayerActionError(message);

        if (message.toLowerCase().includes("scheduled") ||
            message.toLowerCase().includes("live match")) {
          window.alert(message);
        }
      } finally {
        setRemovingPlayerId(null);
      }
  }

  async function handleRemoveAllPlayers() {
    if (!selectedTeam || teamPlayers.length === 0 || removingAllPlayers) {
      return;
    }

    const activePlayerCount = teamPlayers.filter((player) => player.active).length;
    if (activePlayerCount === 0) {
      return;
    }

    const confirmed = window.confirm(
      `Remove all ${activePlayerCount} active players from ${selectedTeam.name}?

Their team assignments will be released so you can select a new squad. Player records, completed match lineups, scorecards and statistics will be preserved. Scheduled or live fixtures will prevent the entire operation.`,
    );

    if (!confirmed) {
      return;
    }

    try {
      setRemovingAllPlayers(true);
      setPlayerActionError("");

      await removeAllPlayersFromTeam(selectedTeam.id);

      // The backend soft-deactivates memberships; it does not delete players.
      setTeamPlayers([]);
      setCaptain(null);
      setSelectedPlayerId("");
      setJerseyNumber("");

      try {
        setAllPlayers(await getPlayers());
      } catch {
        setPlayerActionError(
          "The roster was cleared, but the available-player list could not be refreshed. Close and reopen Manage Players to reload it.",
        );
      }
    } catch (err) {
      setPlayerActionError(
        err instanceof Error
          ? err.message
          : "Unable to remove all players from this team.",
      );
    } finally {
      setRemovingAllPlayers(false);
    }
  }

  function openEditJerseyModal(player: TeamRosterPlayerResponse) {
    setPlayerActionError("");
    setIsPlayersOpen(false);
    setEditingRosterPlayer(player);
    setEditedJerseyNumber(String(player.jerseyNumber));
  }

  function closeEditJerseyModal() {
    if (updatingJersey) {
      return;
    }

    setEditingRosterPlayer(null);
    setEditedJerseyNumber("");
    setPlayerActionError("");
    setIsPlayersOpen(true);
  }

  async function handleUpdateTeamPlayerJersey(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault();

    if (!selectedTeam || !editingRosterPlayer) {
      return;
    }

    const number = Number(editedJerseyNumber);

    if (
      editedJerseyNumber.trim() === "" ||
      !Number.isInteger(number) ||
      number < 0 ||
      number > 99
    ) {
      setPlayerActionError(
        "Jersey number must be a whole number from 0 to 99.",
      );
      return;
    }

    try {
      setUpdatingJersey(true);
      setPlayerActionError("");

      const updatedPlayer = await updateTeamPlayer(
        selectedTeam.id,
        editingRosterPlayer.playerId,
        { jerseyNumber: number },
      );

      setTeamPlayers((current) =>
        current.map((player) =>
          player.playerId === updatedPlayer.playerId
            ? updatedPlayer
            : player,
        ),
      );

      // Keep the captain card synchronized if the captain's jersey changes.
      setCaptain((current) =>
        current?.playerId === updatedPlayer.playerId
          ? { ...current, jerseyNumber: updatedPlayer.jerseyNumber }
          : current,
      );

      setEditingRosterPlayer(null);
      setEditedJerseyNumber("");
      setPlayerActionError("");
      setIsPlayersOpen(true);
    } catch (err) {
      setPlayerActionError(
        err instanceof Error
          ? err.message
          : "Unable to update jersey number.",
      );
    } finally {
      setUpdatingJersey(false);
    }
  }


  async function handleGeneratePublicRosterLink() {
    try {
      setPublicRosterWorking(true);
      setPublicRosterError("");
      setPublicRosterMessage("");
      const access = await generatePublicRosterAccess();
      setPublicRosterAccess(access);
      setPublicRosterMessage("Public team directory link is ready to share.");
    } catch (err) {
      setPublicRosterError(
        err instanceof Error
          ? err.message
          : "Unable to generate the public roster link.",
      );
    } finally {
      setPublicRosterWorking(false);
    }
  }

  async function handleCopyPublicRosterLink() {
    const token = publicRosterAccess?.accessToken;
    if (!token) return;

    const url = `${window.location.origin}/teams/public/${token}`;
    try {
      await navigator.clipboard.writeText(url);
      setPublicRosterMessage("Public roster link copied.");
      setPublicRosterError("");
    } catch {
      setPublicRosterMessage(
        "Copy was blocked by your browser. Select and copy the link from the field.",
      );
    }
  }

  async function handleRevokePublicRosterLink() {
    if (!publicRosterAccess?.active || publicRosterWorking) return;

    const confirmed = window.confirm(
      "Revoke the public team directory link? Anyone using the current link will lose access immediately.",
    );
    if (!confirmed) return;

    try {
      setPublicRosterWorking(true);
      setPublicRosterError("");
      setPublicRosterMessage("");
      await revokePublicRosterAccess();
      setPublicRosterAccess({
        active: false,
        accessToken: null,
        createdAt: publicRosterAccess.createdAt,
      });
      setPublicRosterMessage("Public roster link revoked.");
    } catch (err) {
      setPublicRosterError(
        err instanceof Error
          ? err.message
          : "Unable to revoke the public roster link.",
      );
    } finally {
      setPublicRosterWorking(false);
    }
  }

  const assignedPlayerIds = new Set(teamPlayers.map((player) => player.playerId));
  const availablePlayers = allPlayers.filter(
    (player) =>
      player.active &&
      !assignedPlayerIds.has(player.id) &&
      (player.teams?.length ?? 0) === 0,
  );

  function openCreateModal() {
    setCreateError("");
    setEditingTeam(null);
    setForm({
      name: "",
      shortName: "",
      city: "",
    });
    setIsCreateOpen(true);
  }

  function openEditModal(team: TeamResponse) {
    setCreateError("");
    setEditingTeam(team);

    setForm({
      name: team.name,
      shortName: team.shortName,
      city: team.city ?? "",
    });

    setIsCreateOpen(true);
  }

  function closeCreateModal() {
    if (creating) {
      return;
    }

    setIsCreateOpen(false);
    setCreateError("");
    setEditingTeam(null);
  }

  function handleFormChange(
    field: "name" | "shortName" | "city",
    value: string,
  ) {
    setForm((current) => ({
      ...current,
      [field]: value,
    }));
  }

  
  async function handleCreateTeam(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const normalizedName = form.name.trim().toLowerCase();
    const normalizedShortName = form.shortName.trim().toLowerCase();

    // Check duplicate team name (including inactive teams).
    const duplicateTeamName = teams.some(
      (team) =>
        team.id !== editingTeam?.id &&
        team.name.trim().toLowerCase() === normalizedName
    );

    if (duplicateTeamName) {
      const message = `Team name "${form.name.trim()}" already exists. Please enter a different team name.`;
      setCreateError(message);
      window.alert(message);
      return;
    }

    // Check duplicate short name.
    const duplicateShortName = teams.some(
      (team) =>
        team.id !== editingTeam?.id &&
        team.shortName.trim().toLowerCase() === normalizedShortName
    );

    if (duplicateShortName) {
      const message = `Team short name "${form.shortName.trim()}" already exists. Please enter a different short name.`;
      setCreateError(message);
      window.alert(message);
      return;
    }

    try {
      setCreating(true);
      setCreateError("");

      const request = {
        name: form.name.trim(),
        shortName: form.shortName.trim(),
        city: form.city.trim() || undefined,
      };

      if (editingTeam) {
        await updateTeam(editingTeam.id, request);
      } else {
        await createTeam(request);
      }

      setIsCreateOpen(false);
      setEditingTeam(null);

      setForm({
        name: "",
        shortName: "",
        city: "",
      });

      await loadTeams();
    } catch (err) {
      const message =
        err instanceof Error ? err.message : "Unable to save team.";

      setCreateError(message);

      if (/already exists|duplicate|unique/i.test(message)) {
        window.alert(message);
      }
    } finally {
      setCreating(false);
    }
  }

  async function handleDeactivateTeam(team: TeamResponse) {
    if (!canDeleteTeam || deactivatingTeamId !== null) {
      return;
    }

    const confirmed = window.confirm(
      `Are you sure you want to deactivate ${team.name}?\n\nThe team will be marked inactive, its active roster memberships will be released, and its captain will be cleared. Existing match history and scorecards will be preserved.`
    );

    if (!confirmed) {
      return;
    }

    try {
      setDeactivatingTeamId(team.id);
      setError("");

      await deactivateTeam(team.id);

      window.alert(
        `${team.name} has been deactivated. Its active roster players are now released and may be assigned to another eligible team. Scheduled-match and active-series restrictions still apply.`
      );

      await loadTeams();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to deactivate team."
      );
    } finally {
      setDeactivatingTeamId(null);
    }
  }

  async function handleActivateTeam(team: TeamResponse) {
    if (!canEditTeam || activatingTeamId !== null) {
      return;
    }

    const confirmed = window.confirm(
      `Are you sure you want to activate ${team.name}?`
    );

    if (!confirmed) {
      return;
    }

    try {
      setActivatingTeamId(team.id);
      setError("");

      await activateTeam(team.id);

      await loadTeams();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to activate team."
      );
    } finally {
      setActivatingTeamId(null);
    }
  }

  function resetImportState() {
    setSelectedFile(null);
    setValidation(null);
    setImportError("");

    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  }

  function openImportModal() {
    resetImportState();
    setIsImportOpen(true);
  }

  function closeImportModal() {
    if (validating || importing) {
      return;
    }

    setIsImportOpen(false);
    resetImportState();
  }

  function handleFileChange(file: File | null) {
    setImportError("");
    setValidation(null);

    if (!file) {
      setSelectedFile(null);
      return;
    }

    if (!file.name.toLowerCase().endsWith(".xlsx")) {
      setSelectedFile(null);
      setImportError("Please select an .xlsx Excel file.");

      if (fileInputRef.current) {
        fileInputRef.current.value = "";
      }

      return;
    }

    setSelectedFile(file);
  }

  async function handleValidateImport() {
    if (!selectedFile) {
      setImportError("Please select an Excel file first.");
      return;
    }

    try {
      setValidating(true);
      setImportError("");

      const response = await validateTeamExcel(selectedFile);
      setValidation(response);
    } catch (err) {
      setValidation(null);
      setImportError(
        err instanceof Error
          ? err.message
          : "Unable to validate Excel file.",
      );
    } finally {
      setValidating(false);
    }
  }

  async function handleImportTeams() {
    if (!selectedFile || !validation) {
      return;
    }

    if (validation.errors.length > 0) {
      setImportError("Fix the validation errors before importing.");
      return;
    }

    try {
      setImporting(true);
      setImportError("");

      const response = await importTeamsExcel(selectedFile);
      setValidation(response);

      if (response.errors.length > 0) {
        setImportError(
          "The Excel file could not be imported because validation failed.",
        );
        return;
      }

      setIsImportOpen(false);
      resetImportState();

      await loadTeams();
    } catch (err) {
      setImportError(
        err instanceof Error ? err.message : "Unable to import teams.",
      );
    } finally {
      setImporting(false);
    }
  }

  const canImport =
    selectedFile !== null &&
    validation !== null &&
    validation.errors.length === 0 &&
    !validating &&
    !importing;

  return (
    <>
      <PageMeta
        title="Teams | CricketLocal"
        description="Manage CricketLocal teams."
      />

      <PageBreadcrumb pageTitle="Teams" />

      {canSharePublicRoster && (
        <section className="mb-6 rounded-2xl border border-gray-200 bg-white p-5 shadow-sm dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="max-w-2xl">
              <h3 className="font-semibold text-gray-800 dark:text-white/90">
                Public Team & Player Directory
              </h3>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Share one read-only link to display all active teams and their active players. Visitors can see team names and cities, player names, jersey numbers and captain labels only.
              </p>
              <p className="mt-1 text-xs text-gray-400 dark:text-gray-500">
                The link is specific to this workspace and can be revoked at any time.
              </p>
            </div>

            <div className="flex shrink-0 flex-wrap gap-2">
              {publicRosterAccess?.active && publicRosterAccess.accessToken ? (
                <>
                  <button
                    type="button"
                    onClick={handleCopyPublicRosterLink}
                    disabled={publicRosterWorking}
                    className="inline-flex h-10 items-center justify-center rounded-lg bg-brand-500 px-4 text-sm font-medium text-white transition hover:bg-brand-600 disabled:opacity-50"
                  >
                    Copy Public Link
                  </button>
                  <button
                    type="button"
                    onClick={handleRevokePublicRosterLink}
                    disabled={publicRosterWorking}
                    className="inline-flex h-10 items-center justify-center rounded-lg border border-red-300 px-4 text-sm font-medium text-red-600 transition hover:bg-red-50 disabled:opacity-50 dark:border-red-900 dark:text-red-400 dark:hover:bg-red-950/30"
                  >
                    {publicRosterWorking ? "Please wait..." : "Revoke Link"}
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={handleGeneratePublicRosterLink}
                  disabled={publicRosterWorking || publicRosterAccessLoading}
                  className="inline-flex h-10 items-center justify-center rounded-lg bg-brand-500 px-4 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {publicRosterWorking || publicRosterAccessLoading
                    ? "Loading..."
                    : "Generate Public Link"}
                </button>
              )}
            </div>
          </div>

          {publicRosterAccess?.active && publicRosterAccess.accessToken && (
            <div className="mt-4">
              <label
                htmlFor="public-team-roster-link"
                className="mb-1.5 block text-xs font-medium text-gray-600 dark:text-gray-400"
              >
                Public directory URL
              </label>
              <input
                id="public-team-roster-link"
                type="url"
                readOnly
                value={`${window.location.origin}/teams/public/${publicRosterAccess.accessToken}`}
                onFocus={(event) => event.currentTarget.select()}
                className="h-10 w-full rounded-lg border border-gray-300 bg-gray-50 px-3 text-sm text-gray-700 outline-none dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300"
              />
            </div>
          )}

          {publicRosterAccessLoading && (
            <p className="mt-3 text-xs text-gray-400">Checking public link status...</p>
          )}
          {publicRosterError && (
            <p role="alert" className="mt-3 text-sm text-red-600 dark:text-red-400">
              {publicRosterError}
            </p>
          )}
          {publicRosterMessage && (
            <p role="status" className="mt-3 text-sm text-green-700 dark:text-green-400">
              {publicRosterMessage}
            </p>
          )}
        </section>
      )}

      <div className="space-y-6">
        <div className="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 border-b border-gray-100 px-5 py-5 sm:flex-row sm:items-center sm:justify-between dark:border-gray-800">
            <div>
              <h3 className="font-semibold text-gray-800 dark:text-white/90">
                CricketLocal Teams
              </h3>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                View and manage registered cricket teams.
              </p>
            </div>

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
              <div className="text-sm text-gray-500 dark:text-gray-400 sm:mr-2">
                {loading
                  ? "Loading..."
                  : `${teams.length} team${teams.length === 1 ? "" : "s"}`}
              </div>
              {canCreateTeam && (
                <>
                  <a
                    href="/templates/CricketLocal_Teams_Template.xlsx"
                    download
                    className="inline-flex items-center justify-center rounded-lg border border-gray-300 px-4 py-2.5 text-sm font-medium text-gray-700 transition hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
                  >
                    Download Excel Template
                  </a>

                  <button
                    type="button"
                    onClick={openImportModal}
                    className="inline-flex items-center justify-center rounded-lg border border-brand-500 px-4 py-2.5 text-sm font-medium text-brand-600 transition hover:bg-brand-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
                  >
                    Upload Excel
                  </button>

                  <button
                    type="button"
                    onClick={openCreateModal}
                    className="inline-flex items-center justify-center rounded-lg bg-brand-500 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-brand-600"
                  >
                    + Create Team
                  </button>
                </>
              )}
            </div>
          </div>

          {loading && (
            <div className="p-6 text-center text-sm text-gray-500 dark:text-gray-400">
              Loading teams...
            </div>
          )}

          {!loading && error && (
            <div className="p-6">
              <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                {error}
              </div>
            </div>
          )}

          {!loading && !error && teams.length === 0 && (
            <div className="p-8 text-center">
              <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
                No teams found.
              </p>
              <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                Registered CricketLocal teams will appear here.
              </p>
            </div>
          )}

          {!loading && !error && teams.length > 0 && (
            <div className="max-w-full overflow-x-auto">
              <Table>
                <TableHeader className="border-b border-gray-100 dark:border-white/[0.05]">
                  <TableRow>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Team
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Short Name
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      City
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Status
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Created
                    </TableCell>
                    <TableCell
                      isHeader
                      className="px-5 py-3 text-start font-medium text-gray-500 text-theme-xs dark:text-gray-400"
                    >
                      Actions
                    </TableCell>
                  </TableRow>
                </TableHeader>
                <TableBody className="divide-y divide-gray-100 dark:divide-white/[0.05]">
                {teams.map((team) => (
                  <TableRow key={team.id}>
                    {/* Team */}
                    <TableCell className="px-5 py-4 text-start sm:px-6">
                      <div>
                        <span className="block font-medium text-gray-800 text-theme-sm dark:text-white/90">
                          {team.name}
                        </span>
                        <span className="mt-1 block text-xs text-gray-500 dark:text-gray-400">
                          Team #{team.id}
                        </span>
                      </div>
                    </TableCell>

                    {/* Short Name */}
                    <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                      {team.shortName}
                    </TableCell>

                    {/* City */}
                    <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                      {team.city || "—"}
                    </TableCell>

                    {/* Status */}
                    <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                      <Badge
                        size="sm"
                        color={team.active ? "success" : "error"}
                      >
                        {team.active ? "Active" : "Inactive"}
                      </Badge>
                    </TableCell>

                    {/* Created Date */}
                    <TableCell className="px-4 py-3 text-start text-gray-500 text-theme-sm dark:text-gray-400">
                      {formatCreatedDate(team.createdAt)}
                    </TableCell>

                    {/* Actions */}
                    <TableCell className="px-4 py-3 text-start">
                      <div className="flex flex-wrap gap-2">
                        {canViewTeams && (
                          <button
                            type="button"
                            onClick={() => openPlayersModal(team)}
                            className="rounded-lg border border-brand-500 px-3 py-2 text-xs font-medium text-brand-600 transition hover:bg-brand-50 dark:text-brand-400"
                          >
                            Manage Players
                          </button>
                        )}
                        {/* Edit Team Player Jersey Modal */}
                          <Modal
                            isOpen={editingRosterPlayer !== null}
                            onClose={closeEditJerseyModal}
                            className="max-w-[450px] p-5 sm:p-7"
                          >
                            <form onSubmit={handleUpdateTeamPlayerJersey}>
                              <div className="pr-8">
                                <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
                                  Edit Jersey Number
                                </h3>

                                <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
                                  {editingRosterPlayer?.displayName}
                                </p>
                              </div>

                              {playerActionError && (
                                <div className="mt-5 rounded-lg border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-700 dark:border-error-900/40 dark:bg-error-900/10 dark:text-error-400">
                                  {playerActionError}
                                </div>
                              )}

                              <div className="mt-5">
                                <label
                                  htmlFor="edit-roster-jersey"
                                  className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300"
                                >
                                  Jersey Number
                                </label>

                                <input
                                  id="edit-roster-jersey"
                                  type="number"
                                  min="0"
                                  max="99"
                                  value={editedJerseyNumber}
                                  onChange={(event) =>
                                    setEditedJerseyNumber(event.target.value)
                                  }
                                  required
                                  disabled={updatingJersey}
                                  className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                                />

                                <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
                                  Jersey number must be between 0 and 99 and unique within this team.
                                </p>
                              </div>

                              <div className="mt-7 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                                <button
                                  type="button"
                                  onClick={closeEditJerseyModal}
                                  disabled={updatingJersey}
                                  className="rounded-lg border border-gray-300 px-5 py-3 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50 dark:border-gray-700 dark:text-gray-300"
                                >
                                  Cancel
                                </button>

                                <button
                                  type="submit"
                                  disabled={updatingJersey}
                                  className="rounded-lg bg-brand-500 px-5 py-3 text-sm font-medium text-white hover:bg-brand-600 disabled:opacity-50"
                                >
                                  {updatingJersey ? "Saving..." : "Save Changes"}
                                </button>
                              </div>
                            </form>
                          </Modal>
                        {canEditTeam && team.active && (
                          <button
                            type="button"
                            onClick={() => openEditModal(team)}
                            className="rounded-lg border border-blue-500 px-3 py-2 text-xs font-medium text-blue-600 transition hover:bg-blue-50 dark:text-blue-400"
                          >
                            Edit
                          </button>
                        )}

                        {canDeleteTeam && team.active && (
                          <button
                            type="button"
                            onClick={() => handleDeactivateTeam(team)}
                            disabled={deactivatingTeamId !== null}
                            className="rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 disabled:opacity-50 dark:text-error-400"
                          >
                            {deactivatingTeamId === team.id
                              ? "Deactivating..."
                              : "Deactivate"}
                          </button>
                        )}
                        {!team.active && canEditTeam && (
                          <button
                            type="button"
                            onClick={() => handleActivateTeam(team)}
                            disabled={activatingTeamId !== null}
                            className="rounded-lg border border-success-500 px-3 py-2 text-xs font-medium text-success-600 disabled:opacity-50"
                          >
                            {activatingTeamId === team.id
                              ? "Activating..."
                              : "Activate"}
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
        isOpen={isPlayersOpen}
        onClose={closePlayersModal}
        className="max-h-[90vh] max-w-[900px] overflow-hidden p-5 sm:p-8"
      >
        <div className="flex max-h-[calc(90vh-2rem)] min-h-0 flex-col pr-10">
          <div className="shrink-0">
            <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
              Manage Players
            </h3>
            {selectedTeam && (
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                {selectedTeam.name} ({selectedTeam.shortName})
              </p>
            )}
          </div>

          <div className="mt-6 min-h-0 flex-1 overflow-y-auto pr-1">
            <div className="space-y-6">
              {playersError && (
                <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                  {playersError}
                </div>
              )}
              {playerActionError && (
                <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                  {playerActionError}
                </div>
              )}

              {playersLoading ? (
                <div className="py-10 text-center text-sm text-gray-500 dark:text-gray-400">
                  Loading team players...
                </div>
              ) : (
                <>
                  <div className="rounded-xl border border-gray-200 p-4 dark:border-gray-800">
                    <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
                      <div>
                        <p className="text-xs text-gray-500 dark:text-gray-400">Current Captain</p>
                        <p className="mt-1 font-semibold text-gray-800 dark:text-white/90">
                          {captain ? captain.displayName : "Not assigned"}
                        </p>
                      </div>
                      {captain && (
                        <Badge size="sm" color="success">Jersey #{captain.jerseyNumber}</Badge>
                      )}
                    </div>
                  </div>

                  <div className="rounded-xl border border-gray-200 p-4 dark:border-gray-800">
                    <h4 className="font-semibold text-gray-800 dark:text-white/90">Assign Player</h4>
                    <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                      Only active, unassigned players are listed. Players with an active team assignment must first be released from that team after any scheduled fixture is completed.
                    </p>
                    <div className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-[1fr_160px_auto]">
                      <div>
                        <label htmlFor="team-player-select" className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">Player</label>
                        <select id="team-player-select" value={selectedPlayerId} onChange={(event) => setSelectedPlayerId(event.target.value)} disabled={addingPlayer} className="h-11 w-full rounded-lg border border-gray-300 bg-white px-4 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90">
                          <option value="">Select player</option>
                          {availablePlayers.map((player) => (
                            <option key={player.id} value={player.id}>{player.displayName}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label htmlFor="team-player-jersey" className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">Jersey #</label>
                        <input id="team-player-jersey" type="number" min="0" max="99" value={jerseyNumber} onChange={(event) => setJerseyNumber(event.target.value)} disabled={addingPlayer} placeholder="0–99" className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90" />
                      </div>
                      <div className="flex items-end">
                        <button type="button" onClick={handleAddPlayerToTeam} disabled={addingPlayer || removingPlayerId !== null || removingAllPlayers || !selectedPlayerId || jerseyNumber.trim() === ""} className="h-11 w-full rounded-lg bg-brand-500 px-5 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50 sm:w-auto">
                          {addingPlayer ? "Adding..." : "Add Player"}
                        </button>
                      </div>
                    </div>
                    {availablePlayers.length === 0 && (
                      <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">
                        No unassigned active players are currently available. Remove a player from their previous team after its scheduled fixtures are completed, or deactivate that team to release its roster.
                      </p>
                    )}
                  </div>

                  <div>
                    <div className="mb-3 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                      <div>
                        <h4 className="font-semibold text-gray-800 dark:text-white/90">Team Roster</h4>
                        <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">{teamPlayers.length} player{teamPlayers.length === 1 ? "" : "s"}</p>
                      </div>
                      <div className="flex flex-wrap gap-2">
                        {canDeleteTeam && teamPlayers.length > 0 && (
                          <button
                            type="button"
                            onClick={handleRemoveAllPlayers}
                            disabled={removingAllPlayers || refreshingRoster || settingCaptain || addingPlayer || updatingJersey || removingPlayerId !== null}
                            className="rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-error-400 dark:hover:bg-error-500/10"
                          >
                            {removingAllPlayers ? "Removing..." : "Remove All"}
                          </button>
                        )}
                        <button type="button" onClick={refreshRoster} disabled={refreshingRoster || settingCaptain || addingPlayer || removingPlayerId !== null || removingAllPlayers} className="rounded-lg border border-gray-300 px-3 py-2 text-xs font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]">
                          {refreshingRoster ? "Refreshing..." : "Refresh"}
                        </button>
                      </div>
                    </div>

                    {teamPlayers.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-gray-300 p-8 text-center dark:border-gray-700">
                        <p className="text-sm font-medium text-gray-700 dark:text-gray-300">No players assigned yet.</p>
                      </div>
                    ) : (
                      <div className="max-h-[42vh] max-w-full overflow-auto rounded-xl border border-gray-200 dark:border-gray-800">
                        <Table>
                          <TableHeader className="border-b border-gray-100 dark:border-white/[0.05]">
                            <TableRow>
                              <TableCell isHeader className="px-4 py-3 text-start text-xs font-medium text-gray-500 dark:text-gray-400">Player</TableCell>
                              <TableCell isHeader className="px-4 py-3 text-start text-xs font-medium text-gray-500 dark:text-gray-400">Jersey</TableCell>
                              <TableCell isHeader className="px-4 py-3 text-start text-xs font-medium text-gray-500 dark:text-gray-400">Status</TableCell>
                              <TableCell isHeader className="px-4 py-3 text-start text-xs font-medium text-gray-500 dark:text-gray-400">Captain</TableCell>
                              <TableCell isHeader className="px-4 py-3 text-start text-xs font-medium text-gray-500 dark:text-gray-400">Action</TableCell>
                            </TableRow>
                          </TableHeader>
                          <TableBody className="divide-y divide-gray-100 dark:divide-white/[0.05]">
                            {teamPlayers.map((player) => {
                              const isCaptain = captain?.playerId === player.playerId;
                              return (
                                <TableRow key={player.teamPlayerId}>
                                  <TableCell className="px-4 py-3 text-start"><div><span className="block text-sm font-medium text-gray-800 dark:text-white/90">{player.displayName}</span><span className="block text-xs text-gray-500 dark:text-gray-400">Player #{player.playerId}</span></div></TableCell>
                                  <TableCell className="px-4 py-3 text-sm text-gray-500 dark:text-gray-400">#{player.jerseyNumber}</TableCell>
                                  <TableCell className="px-4 py-3"><Badge size="sm" color={player.active ? "success" : "error"}>{player.active ? "Active" : "Inactive"}</Badge></TableCell>
                                  <TableCell className="px-4 py-3">{isCaptain ? <Badge size="sm" color="warning">Captain</Badge> : <span className="text-xs text-gray-500 dark:text-gray-400">—</span>}</TableCell>
                                  <TableCell className="px-4 py-3">
                                    <div className="flex flex-wrap gap-2">

                                      {canEditTeam && (
                                        <button
                                          type="button"
                                          onClick={() => openEditJerseyModal(player)}
                                          disabled={
                                            !player.active ||
                                            updatingJersey ||
                                            removingPlayerId !== null ||
                                            removingAllPlayers
                                          }
                                          className="rounded-lg border border-blue-500 px-3 py-2 text-xs font-medium text-blue-600 transition hover:bg-blue-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-blue-400"
                                        >
                                          Edit Jersey
                                        </button>
                                      )}

                                      {canEditTeam && (
                                        <button
                                          type="button"
                                          onClick={() => handleSetCaptain(player.playerId)}
                                          disabled={
                                            !player.active ||
                                            isCaptain ||
                                            settingCaptain ||
                                            removingPlayerId !== null ||
                                            removingAllPlayers
                                          }
                                          className="rounded-lg border border-brand-500 px-3 py-2 text-xs font-medium text-brand-600 transition hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
                                        >
                                          {isCaptain
                                            ? "Current Captain"
                                            : settingCaptain
                                              ? "Setting..."
                                              : "Make Captain"}
                                        </button>
                                      )}

                                      {canDeleteTeam && (
                                        <button
                                          type="button"
                                          onClick={() =>
                                            handleRemovePlayer(player.playerId, player.displayName)
                                          }
                                          disabled={
                                            !player.active ||
                                            settingCaptain ||
                                            addingPlayer ||
                                            updatingJersey ||
                                            removingPlayerId !== null ||
                                            removingAllPlayers
                                          }
                                          className="rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-error-400 dark:hover:bg-error-500/10"
                                        >
                                          {removingPlayerId === player.playerId
                                            ? "Removing..."
                                            : "Remove"}
                                        </button>
                                      )}

                                    </div>
                                  </TableCell>
                                </TableRow>
                              );
                            })}
                          </TableBody>
                        </Table>
                      </div>
                    )}
                  </div>
                </>
              )}
            </div>
          </div>

          <div className="shrink-0 flex justify-end pt-4">
            <button type="button" onClick={closePlayersModal} disabled={playersLoading || addingPlayer || settingCaptain || removingPlayerId !== null || removingAllPlayers || refreshingRoster} className="inline-flex h-11 items-center justify-center rounded-lg border border-gray-300 px-5 text-sm font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]">
              Close
            </button>
          </div>
        </div>
      </Modal>

      <Modal
        isOpen={isCreateOpen}
        onClose={closeCreateModal}
        className="max-w-[640px] p-5 sm:p-8"
      >
        <div className="pr-10">
          <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
            {editingTeam ? "Edit Team" : "Create Team"}
          </h3>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            {editingTeam
              ? "Update the team details."
              : "Register a new CricketLocal team."}
          </p>
        </div>

        <form onSubmit={handleCreateTeam} className="mt-6 space-y-5">
          {createError && (
            <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
              {createError}
            </div>
          )}

          <div>
            <label
              htmlFor="team-name"
              className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              Team Name
            </label>
            <input
              id="team-name"
              type="text"
              value={form.name}
              onChange={(event) =>
                handleFormChange("name", event.target.value)
              }
              maxLength={100}
              required
              placeholder="e.g. CMR WARRIORS"
              className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
            />
          </div>

          <div>
            <label
              htmlFor="team-short-name"
              className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              Short Name
            </label>
            <input
              id="team-short-name"
              type="text"
              value={form.shortName}
              onChange={(event) =>
                handleFormChange("shortName", event.target.value)
              }
              maxLength={20}
              required
              placeholder="e.g. WARRIORS"
              className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
            />
          </div>

          <div>
            <label
              htmlFor="team-city"
              className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              City
            </label>
            <input
              id="team-city"
              type="text"
              value={form.city}
              onChange={(event) =>
                handleFormChange("city", event.target.value)
              }
              maxLength={100}
              placeholder="e.g. Vizianagaram"
              className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
            />
          </div>

          <div className="flex flex-col-reverse gap-3 pt-2 sm:flex-row sm:justify-end">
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
              disabled={creating}
              className="inline-flex h-11 items-center justify-center rounded-lg bg-brand-500 px-5 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {creating
                ? editingTeam
                  ? "Saving..."
                  : "Creating..."
                : editingTeam
                  ? "Save Changes"
                  : "Create Team"}
            </button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={isImportOpen}
        onClose={closeImportModal}
        className="max-w-[760px] p-5 sm:p-8"
      >
        <div className="pr-10">
          <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
            Import Teams from Excel
          </h3>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Upload the predefined CricketLocal Excel template and validate it
            before importing.
          </p>
        </div>

        <div className="mt-6 space-y-5">
          <div className="rounded-xl border border-dashed border-gray-300 p-5 dark:border-gray-700">
            <label
              htmlFor="team-excel-file"
              className="block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              Excel File
            </label>

            <input
              ref={fileInputRef}
              id="team-excel-file"
              type="file"
              accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              onChange={(event) =>
                handleFileChange(event.target.files?.[0] ?? null)
              }
              className="mt-3 block w-full cursor-pointer rounded-lg border border-gray-300 bg-white text-sm text-gray-700 file:mr-4 file:border-0 file:bg-gray-100 file:px-4 file:py-2.5 file:text-sm file:font-medium file:text-gray-700 hover:file:bg-gray-200 dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300 dark:file:bg-gray-800 dark:file:text-gray-300"
            />

            <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
              Only .xlsx files are supported.
            </p>

            {selectedFile && (
              <div className="mt-4 rounded-lg bg-gray-50 px-4 py-3 text-sm text-gray-700 dark:bg-white/[0.03] dark:text-gray-300">
                Selected:{" "}
                <span className="font-medium">{selectedFile.name}</span>
              </div>
            )}
          </div>

          {importError && (
            <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
              {importError}
            </div>
          )}

          {validation && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="rounded-xl border border-gray-200 p-4 dark:border-gray-800">
                  <p className="text-xs text-gray-500 dark:text-gray-400">
                    Total Rows
                  </p>
                  <p className="mt-1 text-xl font-semibold text-gray-800 dark:text-white/90">
                    {validation.totalRows}
                  </p>
                </div>

                <div className="rounded-xl border border-gray-200 p-4 dark:border-gray-800">
                  <p className="text-xs text-gray-500 dark:text-gray-400">
                    Validation Errors
                  </p>
                  <p className="mt-1 text-xl font-semibold text-gray-800 dark:text-white/90">
                    {validation.errors.length}
                  </p>
                </div>
              </div>

              {validation.errors.length === 0 ? (
                <div className="rounded-xl border border-success-200 bg-success-50 p-4 text-sm text-success-700 dark:border-success-500/20 dark:bg-success-500/10 dark:text-success-400">
                  Validation successful. {validation.totalRows} team
                  {validation.totalRows === 1 ? "" : "s"} ready to import.
                </div>
              ) : (
                <div className="rounded-xl border border-error-200 bg-error-50 p-4 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
                  <p className="text-sm font-medium text-error-700 dark:text-error-400">
                    Please fix the following Excel errors:
                  </p>

                  <div className="mt-3 max-h-56 overflow-y-auto">
                    <div className="space-y-2">
                      {validation.errors.map((item, index) => (
                        <div
                          key={`${item.rowNumber}-${item.message}-${index}`}
                          className="rounded-lg bg-white/70 px-3 py-2 text-sm text-error-700 dark:bg-gray-900/40 dark:text-error-300"
                        >
                          <span className="font-medium">
                            Row {item.rowNumber}:
                          </span>{" "}
                          {item.message}
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              )}
            </div>
          )}

          <div className="flex flex-col-reverse gap-3 pt-2 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={closeImportModal}
              disabled={validating || importing}
              className="inline-flex h-11 items-center justify-center rounded-lg border border-gray-300 px-5 text-sm font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
            >
              Cancel
            </button>

            <button
              type="button"
              onClick={handleValidateImport}
              disabled={!selectedFile || validating || importing}
              className="inline-flex h-11 items-center justify-center rounded-lg border border-brand-500 px-5 text-sm font-medium text-brand-600 transition hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
            >
              {validating ? "Validating..." : "Validate Excel"}
            </button>

            <button
              type="button"
              onClick={handleImportTeams}
              disabled={!canImport}
              className="inline-flex h-11 items-center justify-center rounded-lg bg-brand-500 px-5 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {importing ? "Importing..." : "Import Teams"}
            </button>
          </div>
        </div>
      </Modal>
    </>
  );
}