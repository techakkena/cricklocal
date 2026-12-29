import { API_BASE_URL } from "../api/apiClient";
import { Link, useLocation } from "react-router";
import { usePermissions } from "../context/PermissionContext";
import { useEffect, useRef, useState } from "react";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import Badge from "../components/ui/badge/Badge";
import Button from "../components/ui/button/Button";
import { Modal } from "../components/ui/modal";
import {
  activatePlayer,
  createPlayer,
  deactivatePlayer,
  getPlayers,
  importPlayersExcel,
  updatePlayer,
  uploadPlayerPhoto,
  validatePlayerExcel,
  type CreatePlayerRequest,
  type PlayerImportResponse,
} from "../api/playersApi";
import type {
  BattingStyle,
  BowlingStyle,
  PlayerResponse,
  PlayerRole,
} from "../api/types";

const initialForm: CreatePlayerRequest = {
  firstName: "",
  lastName: "",
  displayName: "",
  phone: "",
  battingStyle: null,
  bowlingStyle: null,
  role: null,
};

function formatRole(role: PlayerRole): string {
  switch (role) {
    case "ALL_ROUNDER":
      return "All Rounder";
    case "WICKET_KEEPER":
      return "Wicket Keeper";
    case "BATTER":
      return "Batter";
    case "BOWLER":
      return "Bowler";
    case "UNSPECIFIED":
      return "Not provided";
    default:
      return role;
  }
}

function formatBattingStyle(
  style: BattingStyle | null | undefined,
): string {
  if (!style) return "Not provided";

  return style === "LEFT_HAND" ? "Left Hand" : "Right Hand";
}

function formatBowlingStyle(
  style: BowlingStyle | null | undefined,
): string {
  if (!style) return "Not provided";

  switch (style) {
    case "RIGHT_ARM_FAST":
      return "Right Arm Fast";
    case "RIGHT_ARM_MEDIUM":
      return "Right Arm Medium";
    case "RIGHT_ARM_OFF_SPIN":
      return "Right Arm Off Spin";
    case "RIGHT_ARM_LEG_SPIN":
      return "Right Arm Leg Spin";
    case "LEFT_ARM_FAST":
      return "Left Arm Fast";
    case "LEFT_ARM_MEDIUM":
      return "Left Arm Medium";
    case "LEFT_ARM_ORTHODOX":
      return "Left Arm Orthodox";
    case "LEFT_ARM_WRIST_SPIN":
      return "Left Arm Wrist Spin";
    case "NONE":
      return "None";
    default:
      return style;
  }
}

function getInitials(player: PlayerResponse): string {
  const first = player.firstName?.charAt(0) ?? "";
  const last = player.lastName?.charAt(0) ?? "";

  return `${first}${last}`.toUpperCase() || player.displayName.charAt(0);
}

export default function Players() {
  const location = useLocation();
  const { hasPermission } = usePermissions();

  const canViewPlayers = hasPermission("PLAYERS", "VIEW");
  const canCreatePlayer = hasPermission("PLAYERS", "CREATE");
  const canEditPlayer = hasPermission("PLAYERS", "EDIT");
  const canDeletePlayer = hasPermission("PLAYERS", "DELETE");

  const [players, setPlayers] = useState<PlayerResponse[]>([]);

  const playerIdParam = new URLSearchParams(location.search).get("playerId");

  const selectedPlayerId = playerIdParam
    ? Number(playerIdParam)
    : null;

  const isPlayerFilterActive =
    selectedPlayerId !== null &&
    Number.isInteger(selectedPlayerId) &&
    selectedPlayerId > 0;

  const visiblePlayers: PlayerResponse[] = isPlayerFilterActive
    ? players.filter((player) => player.id === selectedPlayerId)
    : players;

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [editingPlayerId, setEditingPlayerId] = useState<number | null>(null);
  const [statusActionPlayerId, setStatusActionPlayerId] = useState<number | null>(null);
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [form, setForm] = useState<CreatePlayerRequest>(initialForm);
  const [formError, setFormError] = useState("");
  const [creating, setCreating] = useState(false);
  const [photoFile, setPhotoFile] = useState<File | null>(null);
  const [existingPhotoUrl, setExistingPhotoUrl] = useState<string | null>(null);

  const [isImportModalOpen, setIsImportModalOpen] = useState(false);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [validating, setValidating] = useState(false);
  const [importing, setImporting] = useState(false);
  const [importError, setImportError] = useState("");
  const [validation, setValidation] =
    useState<PlayerImportResponse | null>(null);

  const fileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (canViewPlayers) {
      loadPlayers();
    } else {
      setLoading(false);
    }
  }, [canViewPlayers]);

  async function loadPlayers() {
    try {
      setLoading(true);
      setError("");

      const data = await getPlayers();
      setPlayers(data);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Failed to load players.",
      );
    } finally {
      setLoading(false);
    }
  }

  function openCreateModal() {
    setEditingPlayerId(null);
    setForm(initialForm);
    setFormError("");
    setPhotoFile(null);
    setExistingPhotoUrl(null);
    setIsCreateModalOpen(true);
  }

  function closeCreateModal() {
    if (creating) {
      return;
    }

    setIsCreateModalOpen(false);
    setEditingPlayerId(null);
    setForm(initialForm);
    setFormError("");
    setPhotoFile(null);
    setExistingPhotoUrl(null);
  }

  function openEditModal(player: PlayerResponse) {
    setEditingPlayerId(player.id);
    setPhotoFile(null);
    setExistingPhotoUrl(player.photoUrl ?? null);

    setForm({
      firstName: player.firstName ?? "",
      lastName: player.lastName ?? "",
      displayName: player.displayName,
      phone: player.phone ?? "",
      battingStyle: player.battingStyle ?? null,
      bowlingStyle: player.bowlingStyle ?? null,
      role: player.role === "UNSPECIFIED" ? null : player.role,
    });

    setFormError("");
    setIsCreateModalOpen(true);
  }

  function handleInputChange(
    field: keyof CreatePlayerRequest,
    value: string,
  ) {
    setForm((current) => ({
      ...current,
      [field]: value,
    }));
  }

  async function handleCreatePlayer(
    event: React.FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault();

    if (!form.firstName.trim()) {
      setFormError("First name is required.");
      return;
    }
    if (!form.displayName.trim()) {
      setFormError("Display name is required.");
      return;
    }
    if (photoFile) {
      if (!["image/jpeg", "image/png"].includes(photoFile.type)) {
        setFormError("Player photos must be JPEG or PNG.");
        return;
      }
      if (photoFile.size > 5 * 1024 * 1024) {
        setFormError("Player photos must be 5 MB or smaller.");
        return;
      }
    }

    try {
      setCreating(true);
      setFormError("");

      const request: CreatePlayerRequest = {
        firstName: form.firstName.trim(),
        lastName: form.lastName?.trim() || undefined,
        displayName: form.displayName.trim(),
        phone: form.phone?.trim() || undefined,
        battingStyle: form.battingStyle || null,
        bowlingStyle: form.bowlingStyle || null,
        role: form.role || null,
      };

      let savedPlayer: PlayerResponse;
      if (editingPlayerId !== null) {
        savedPlayer = await updatePlayer(editingPlayerId, request);
        setPlayers((current) => current.map((player) =>
          player.id === savedPlayer.id ? savedPlayer : player,
        ));
      } else {
        savedPlayer = await createPlayer(request);
        setPlayers((current) => [savedPlayer, ...current]);
        setEditingPlayerId(savedPlayer.id);
      }

      if (photoFile) {
        await uploadPlayerPhoto(savedPlayer.id, photoFile);
        setExistingPhotoUrl(savedPlayer.photoUrl ?? `/api/public/players/${savedPlayer.id}/photo`);
        setPhotoFile(null);
      }

      await loadPlayers();
      setIsCreateModalOpen(false);
      setForm(initialForm);
      setEditingPlayerId(null);
      setPhotoFile(null);
      setExistingPhotoUrl(null);
    } catch (err) {
      setFormError(
        err instanceof Error
          ? err.message
          : "Failed to save player. The player record may already have been saved; retry to complete the photo upload.",
      );
    } finally {
      setCreating(false);
    }
  }

  async function handleDeactivatePlayer(player: PlayerResponse) {
    const confirmed = window.confirm(
      `Deactivate ${player.displayName}?\n\nThe player must first be removed from all active team rosters. Existing match history will be preserved.`,
    );

    if (!confirmed) {
      return;
    }

    try {
      setStatusActionPlayerId(player.id);
      setError("");

      const updatedPlayer = await deactivatePlayer(player.id);

      setPlayers((current) =>
        current.map((item) =>
          item.id === updatedPlayer.id
            ? updatedPlayer
            : item,
        ),
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to deactivate player.",
      );
    } finally {
      setStatusActionPlayerId(null);
    }
  }

  async function handleActivatePlayer(playerId: number) {
    try {
      setStatusActionPlayerId(playerId);
      setError("");

      const updatedPlayer = await activatePlayer(playerId);

      setPlayers((current) =>
        current.map((item) =>
          item.id === updatedPlayer.id
            ? updatedPlayer
            : item,
        ),
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to activate player.",
      );
    } finally {
      setStatusActionPlayerId(null);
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
    setIsImportModalOpen(true);
  }

  function closeImportModal() {
    if (validating || importing) {
      return;
    }

    setIsImportModalOpen(false);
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

      const response = await validatePlayerExcel(selectedFile);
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

  async function handleImportPlayers() {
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

      const response = await importPlayersExcel(selectedFile);

      setValidation(response);

      if (response.errors.length > 0) {
        setImportError(
          "The Excel file could not be imported because validation failed.",
        );
        return;
      }

      setIsImportModalOpen(false);
      resetImportState();

      await loadPlayers();
    } catch (err) {
      setImportError(
        err instanceof Error ? err.message : "Unable to import players.",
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

  if (!canViewPlayers) {
          return (
            <>
              <PageMeta
                title="Players | CricketLocal"
                description="Player management."
              />

              <PageBreadcrumb pageTitle="Players" />

              <div className="rounded-xl border border-error-200 bg-error-50 p-5 text-sm text-error-700 dark:border-error-900/40 dark:bg-error-900/10 dark:text-error-400">
                You do not have permission to view players.
              </div>
            </>
          );
        }
        return (
          <>
            <PageMeta
              title="Players | CricketLocal"
              description="Manage CricketLocal players and player profiles."
            />

            <PageBreadcrumb pageTitle="Players" />

            <div className="space-y-6">
            {/* Header */}
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-xl font-semibold text-gray-800 dark:text-white/90">
              Players
            </h1>

            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Manage player profiles and their team memberships.
            </p>
          </div>

          {canCreatePlayer && (
            <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
              <a
                href="/templates/CricketLocal_Players_Template.xlsx"
                download
                className="inline-flex h-10 items-center justify-center rounded-lg border border-gray-300 px-4 text-sm font-medium text-gray-700 transition hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
              >
                Download Excel Template
              </a>

              <button
                type="button"
                onClick={openImportModal}
                className="inline-flex h-10 items-center justify-center rounded-lg border border-brand-500 px-4 text-sm font-medium text-brand-600 transition hover:bg-brand-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
              >
                Upload Excel
              </button>

              <Button size="sm" onClick={openCreateModal}>
                + Add Player
              </Button>
            </div>
          )}
        </div>
        {/* Error */}
        {error && (
          <div className="rounded-xl border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-700 dark:border-error-900/40 dark:bg-error-900/10 dark:text-error-400">
            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <span>{error}</span>

              <button
                type="button"
                onClick={loadPlayers}
                className="font-medium underline hover:no-underline"
              >
                Retry
              </button>
            </div>
          </div>
        )}

        {/* Players table */}
        <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="border-b border-gray-200 px-5 py-4 dark:border-gray-800">
            <div className="flex items-center justify-between gap-3">
              <div>
                <h2 className="font-medium text-gray-800 dark:text-white/90">
                  Player Directory
                </h2>

                <p className="text-sm text-gray-500 dark:text-gray-400">
                  {visiblePlayers.length} player
                  {visiblePlayers.length === 1 ? "" : "s"}
                </p>
              </div>
            </div>
          </div>

          {loading ? (
            <div className="px-5 py-12 text-center text-sm text-gray-500 dark:text-gray-400">
              Loading players...
            </div>
            ) : visiblePlayers.length === 0 ? (
            <div className="px-5 py-12 text-center">
              <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
                {isPlayerFilterActive
                  ? "Selected player not found."
                  : "No players found."}
              </p>

              {isPlayerFilterActive ? (
                <Link
                  to="/players"
                  className="mt-4 inline-flex rounded-lg bg-brand-500 px-4 py-2 text-sm font-medium text-white hover:bg-brand-600"
                >
                  View All Players
                </Link>
              ) : (
                <>
                  <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                    Add your first player to get started.
                  </p>

                  <div className="mt-4">
                    <Button size="sm" onClick={openCreateModal}>
                      + Add Player
                    </Button>
                  </div>
                </>
              )}
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-[1050px] w-full">
                <thead>
                  <tr className="border-b border-gray-100 dark:border-gray-800">
                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Player
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Role
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Batting
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Bowling
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Phone
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Teams
                    </th>

                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Status
                    </th>
                    <th className="px-5 py-3 text-left text-xs font-medium uppercase tracking-wider text-gray-500 dark:text-gray-400">
                      Actions
                    </th>
                  </tr>
                </thead>

                <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                  {visiblePlayers.map((player) => (
                    <tr
                      key={player.id}
                      className="transition hover:bg-gray-50 dark:hover:bg-white/[0.02]"
                    >
                      <td className="px-5 py-4">
                        <div className="flex items-center gap-3">
                          <div className="relative flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded-full bg-brand-50 text-sm font-semibold text-brand-600 dark:bg-brand-500/10 dark:text-brand-400">
                            {getInitials(player)}
                            {player.photoUrl && (
                              <img
                                src={`${API_BASE_URL}${player.photoUrl}`}
                                alt={player.displayName}
                                className="absolute inset-0 h-full w-full object-cover"
                                onError={(event) => event.currentTarget.remove()}
                              />
                            )}
                          </div>

                          <div className="min-w-0">
                            <p className="truncate font-medium text-gray-800 dark:text-white/90">
                              {player.displayName}
                            </p>

                            <p className="truncate text-xs text-gray-500 dark:text-gray-400">
                              {player.firstName}
                              {player.lastName
                                ? ` ${player.lastName}`
                                : ""}
                            </p>
                          </div>
                        </div>
                      </td>

                      <td className="px-5 py-4">
                        <span className="text-sm text-gray-700 dark:text-gray-300">
                          {formatRole(player.role)}
                        </span>
                      </td>

                      <td className="px-5 py-4">
                        <span className="text-sm text-gray-700 dark:text-gray-300">
                          {formatBattingStyle(player.battingStyle)}
                        </span>
                      </td>

                      <td className="px-5 py-4">
                        <span className="text-sm text-gray-700 dark:text-gray-300">
                          {formatBowlingStyle(player.bowlingStyle)}
                        </span>
                      </td>

                      <td className="px-5 py-4">
                        <span className="text-sm text-gray-600 dark:text-gray-400">
                          {player.phone || "—"}
                        </span>
                      </td>

                      <td className="px-5 py-4">
                        {player.teams.length === 0 ? (
                          <span className="text-sm text-gray-400">
                            No team
                          </span>
                        ) : (
                          <div className="flex flex-wrap gap-1.5">
                            {player.teams.map((team) => (
                              <span
                                key={team.teamId}
                                className="rounded-md bg-gray-100 px-2 py-1 text-xs font-medium text-gray-700 dark:bg-white/5 dark:text-gray-300"
                              >
                                {team.shortName || team.teamName}
                              </span>
                            ))}
                          </div>
                        )}
                      </td>

                      <td className="px-5 py-4">
                        <Badge
                          size="sm"
                          color={player.active ? "success" : "error"}
                        >
                          {player.active ? "Active" : "Inactive"}
                        </Badge>
                      </td>
                      <td className="px-5 py-4">
                        <div className="flex flex-wrap gap-2">

                          {canEditPlayer && (
                            <button
                              type="button"
                              onClick={() => openEditModal(player)}
                              className="rounded-lg border border-brand-500 px-3 py-2 text-xs font-medium text-brand-600 transition hover:bg-brand-50 dark:text-brand-400 dark:hover:bg-brand-500/10"
                            >
                              Edit
                            </button>
                          )}

                          {player.active && canDeletePlayer && (
                            <button
                              type="button"
                              onClick={() => handleDeactivatePlayer(player)}
                              disabled={statusActionPlayerId === player.id}
                              className="rounded-lg border border-error-500 px-3 py-2 text-xs font-medium text-error-600 transition hover:bg-error-50 disabled:opacity-50 dark:text-error-400"
                            >
                              {statusActionPlayerId === player.id
                                ? "Deactivating..."
                                : "Deactivate"}
                            </button>
                          )}

                          {!player.active && canEditPlayer && (
                            <button
                              type="button"
                              onClick={() => handleActivatePlayer(player.id)}
                              disabled={statusActionPlayerId === player.id}
                              className="rounded-lg border border-success-500 px-3 py-2 text-xs font-medium text-success-600 transition hover:bg-success-50 disabled:opacity-50 dark:text-success-400"
                            >
                              {statusActionPlayerId === player.id
                                ? "Activating..."
                                : "Activate"}
                            </button>
                          )}

                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      {/* Create Player Modal */}
      <Modal
        isOpen={isCreateModalOpen}
        onClose={closeCreateModal}
        className="max-w-[700px] p-5 lg:p-8"
      >
        <form onSubmit={handleCreatePlayer}>
          <div className="mb-6">
            <h2 className="text-xl font-semibold text-gray-800 dark:text-white/90">
              {editingPlayerId !== null ? "Edit Player" : "Add Player"}
            </h2>

            <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
              Create a global player profile. Team membership can be managed
              separately.
            </p>
          </div>

          {formError && (
            <div className="mb-5 rounded-lg border border-error-200 bg-error-50 px-4 py-3 text-sm text-error-700 dark:border-error-900/40 dark:bg-error-900/10 dark:text-error-400">
              {formError}
            </div>
          )}

          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
            {/* First Name */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                First Name <span className="text-error-500">*</span>
              </label>

              <input
                type="text"
                value={form.firstName}
                onChange={(event) =>
                  handleInputChange("firstName", event.target.value)
                }
                maxLength={50}
                required
                placeholder="Enter first name"
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition placeholder:text-gray-400 focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:placeholder:text-gray-500"
              />
            </div>

            {/* Last Name */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Last Name
              </label>

              <input
                type="text"
                value={form.lastName}
                onChange={(event) =>
                  handleInputChange("lastName", event.target.value)
                }
                maxLength={50}
                placeholder="Enter last name"
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition placeholder:text-gray-400 focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:placeholder:text-gray-500"
              />
            </div>

            {/* Display Name */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Display Name <span className="text-error-500">*</span>
              </label>

              <input
                type="text"
                value={form.displayName}
                onChange={(event) =>
                  handleInputChange("displayName", event.target.value)
                }
                maxLength={100}
                required
                placeholder="Example: Virat Kohli"
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition placeholder:text-gray-400 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
              />
            </div>

            {/* Phone */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Phone
              </label>

              <input
                type="tel"
                value={form.phone}
                onChange={(event) =>
                  handleInputChange("phone", event.target.value)
                }
                maxLength={20}
                placeholder="Enter phone number"
                className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-4 text-sm text-gray-800 outline-none transition placeholder:text-gray-400 focus:border-brand-500 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
              />
            </div>

            {/* Role */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Role <span className="text-error-500">*</span>
              </label>

              <select
                value={form.role ?? ""}
                onChange={(event) =>
                  handleInputChange("role", event.target.value)
                }
              >
                <option value="">Not provided</option>
                <option value="BATTER">Batter</option>
                <option value="BOWLER">Bowler</option>
                <option value="ALL_ROUNDER">All Rounder</option>
                <option value="WICKET_KEEPER">Wicket Keeper</option>
              </select>
            </div>

            {/* Batting Style */}
            <div>
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Batting Style <span className="text-error-500">*</span>
              </label>

              <select
                value={form.battingStyle ?? ""}
                onChange={(event) =>
                  handleInputChange("battingStyle", event.target.value)
                }
              >
                <option value="">Not provided</option>
                <option value="RIGHT_HAND">Right Hand</option>
                <option value="LEFT_HAND">Left Hand</option>
              </select>
            </div>

            {/* Bowling Style */}
            <div className="sm:col-span-2">
              <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                Bowling Style <span className="text-error-500">*</span>
              </label>

              <select
                value={form.bowlingStyle ?? ""}
                onChange={(event) =>
                  handleInputChange("bowlingStyle", event.target.value)
                }
              >
                <option value="">Not provided</option>
                <option value="NONE">None</option>
                <option value="RIGHT_ARM_FAST">Right Arm Fast</option>
                <option value="RIGHT_ARM_MEDIUM">Right Arm Medium</option>
                <option value="RIGHT_ARM_OFF_SPIN">
                  Right Arm Off Spin
                </option>
                <option value="RIGHT_ARM_LEG_SPIN">
                  Right Arm Leg Spin
                </option>
                <option value="LEFT_ARM_FAST">Left Arm Fast</option>
                <option value="LEFT_ARM_MEDIUM">Left Arm Medium</option>
                <option value="LEFT_ARM_ORTHODOX">
                  Left Arm Orthodox
                </option>
                <option value="LEFT_ARM_WRIST_SPIN">
                  Left Arm Wrist Spin
                </option>
              </select>
            </div>
          </div>

          <div className="mt-5 rounded-xl border border-dashed border-gray-300 p-4 dark:border-gray-700 sm:col-span-2">
            <label className="mb-2 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Player photo
            </label>
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
              <div className="flex h-16 w-16 items-center justify-center overflow-hidden rounded-full bg-brand-50 text-sm font-semibold text-brand-600 dark:bg-brand-500/10 dark:text-brand-400">
                {existingPhotoUrl ? (
                  <img
                    src={`${API_BASE_URL}${existingPhotoUrl}`}
                    alt="Current player"
                    className="h-full w-full object-cover"
                    onError={(event) => event.currentTarget.remove()}
                  />
                ) : (
                  "Photo"
                )}
              </div>
              <div className="min-w-0 flex-1">
                <input
                  type="file"
                  accept="image/jpeg,image/png"
                  onChange={(event) => setPhotoFile(event.target.files?.[0] ?? null)}
                  disabled={creating}
                  className="block w-full cursor-pointer text-sm text-gray-700 file:mr-3 file:rounded-lg file:border-0 file:bg-gray-100 file:px-3 file:py-2 file:text-sm file:font-medium dark:text-gray-300 dark:file:bg-gray-800"
                />
                <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                  JPEG or PNG, maximum 5 MB. {photoFile ? `Selected: ${photoFile.name}` : "Choose a new photo to upload or leave unchanged."}
                </p>
              </div>
            </div>
          </div>

          {/* Actions */}
          <div className="mt-7 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={closeCreateModal}
              disabled={creating}
              className="inline-flex items-center justify-center gap-2 rounded-lg border border-gray-300 bg-white px-4 py-3 text-sm font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:bg-gray-800 dark:text-gray-400 dark:hover:bg-white/[0.03]"
            >
              Cancel
            </button>

            <button
              type="submit"
              disabled={creating}
              className="inline-flex items-center justify-center gap-2 rounded-lg bg-brand-500 px-4 py-3 text-sm font-medium text-white shadow-theme-xs transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:bg-brand-300 disabled:opacity-50"
            >
              {creating
              ? editingPlayerId !== null
                ? "Saving..."
                : "Creating..."
              : editingPlayerId !== null
                ? "Save Changes"
                : "Create Player"}
            </button>
          </div>
        </form>
      </Modal>

      {/* Import Players Modal */}
      <Modal
        isOpen={isImportModalOpen}
        onClose={closeImportModal}
        className="max-w-[760px] p-5 sm:p-8"
      >
        <div className="pr-10">
          <h3 className="text-xl font-semibold text-gray-800 dark:text-white/90">
            Import Players from Excel
          </h3>

          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Upload the predefined CricketLocal Excel template and validate it
            before importing.
          </p>
        </div>

        <div className="mt-6 space-y-5">
          {/* File selection */}
          <div className="rounded-xl border border-dashed border-gray-300 p-5 dark:border-gray-700">
            <label
              htmlFor="player-excel-file"
              className="block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
              Excel File
            </label>

            <input
              ref={fileInputRef}
              id="player-excel-file"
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

          {/* Import error */}
          {importError && (
            <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
              {importError}
            </div>
          )}

          {/* Validation result */}
          {validation && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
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
                    Ready to Import
                  </p>

                  <p className="mt-1 text-xl font-semibold text-gray-800 dark:text-white/90">
                    {validation.errors.length === 0
                      ? validation.totalRows
                      : 0}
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
                  Validation successful. {validation.totalRows} player
                  {validation.totalRows === 1 ? "" : "s"} ready to import.
                </div>
              ) : (
                <div className="rounded-xl border border-error-200 bg-error-50 p-4 dark:border-error-500/20 dark:bg-error-500/10">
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

          {/* Actions */}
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
              onClick={handleImportPlayers}
              disabled={!canImport}
              className="inline-flex h-11 items-center justify-center rounded-lg bg-brand-500 px-5 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {importing ? "Importing..." : "Import Players"}
            </button>
          </div>
        </div>
      </Modal>
    </>
  );
}