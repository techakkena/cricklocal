import { useCallback, useEffect, useMemo, useState } from "react";
import {
  addPlayerToTeam,
  getTeamCaptain,
  getTeamPlayers,
  setTeamCaptain,
  type TeamCaptainResponse,
  type TeamRosterPlayerResponse,
} from "../api/teamsApi";
import { getPlayers } from "../api/playersApi";
import { getSeries } from "../api/seriesApi";
import type { PlayerResponse, PlayerRole, SeriesResponse } from "../api/types";
import { usePermissions } from "../context/PermissionContext";
import { useAuth } from "../context/AuthContext";
import {
  getLivePlayerDistributionAccess,
  startLivePlayerDistribution,
  updateLivePlayerDistribution,
  revokeLivePlayerDistribution,
  type LivePlayerDistributionSnapshot,
  type LivePlayerDistributionAccessResponse,
  type LivePlayerDistributionTeamPlayer,
} from "../api/playerDistributionApi";

type DraftSide = "A" | "B";

interface DraftPick {
  pickNumber: number;
  side: DraftSide;
  teamId: number;
  playerId: number;
  playerName: string;
  category: string;
  jerseyNumber: number;
}

const categoryLabel = (role: PlayerRole | null | undefined): string => {
  switch (role) {
    case "BATTER":
      return "BATSMAN";
    case "BOWLER":
      return "BOWLER";
    case "ALL_ROUNDER":
      return "ALL ROUNDER";
    case "WICKET_KEEPER":
      return "WICKET KEEPER";
    default:
      return "UNSPECIFIED";
  }
};

const inputClass =
  "h-11 w-full rounded-lg border border-gray-300 bg-white px-3 text-sm text-gray-800 outline-none transition focus:border-brand-500 focus:ring-2 focus:ring-brand-500/10 disabled:cursor-not-allowed disabled:bg-gray-100 disabled:opacity-70 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90 dark:disabled:bg-white/[0.04]";

const primaryButtonClass =
  "inline-flex h-10 items-center justify-center rounded-lg bg-brand-500 px-4 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50";

const secondaryButtonClass =
  "inline-flex h-10 items-center justify-center rounded-lg border border-gray-300 px-4 text-sm font-medium text-gray-700 transition hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]";

export default function PlayerDistribution() {
  const { hasPermission, loading: permissionsLoading } = usePermissions();
  const { user } = useAuth();
  const canEditTeams = hasPermission("TEAMS", "EDIT");
  const canManageLiveLink =
    canEditTeams && (user?.role === "ADMIN" || user?.role === "SUPER_ADMIN");

  const [series, setSeries] = useState<SeriesResponse[]>([]);
  const [players, setPlayers] = useState<PlayerResponse[]>([]);
  const [selectedSeriesId, setSelectedSeriesId] = useState<number | null>(null);
  const [teamAId, setTeamAId] = useState<number | null>(null);
  const [teamBId, setTeamBId] = useState<number | null>(null);
  const [rostersByTeam, setRostersByTeam] = useState<
    Record<number, TeamRosterPlayerResponse[]>
  >({});
  const [captainsByTeam, setCaptainsByTeam] = useState<
    Record<number, TeamCaptainResponse | null>
  >({});
  const [captainAId, setCaptainAId] = useState("");
  const [captainBId, setCaptainBId] = useState("");
  const [firstPickSide, setFirstPickSide] = useState<DraftSide>("A");
  const [picks, setPicks] = useState<DraftPick[]>([]);
  const [nextPlayerId, setNextPlayerId] = useState("");
  const [playerSearch, setPlayerSearch] = useState("");
  const [distributionListView, setDistributionListView] = useState<
    "UNREGISTERED" | "ALL"
  >("UNREGISTERED");
  const [isDistributionListExpanded, setIsDistributionListExpanded] =
    useState(false);
  const [loading, setLoading] = useState(true);
  const [rostersLoading, setRostersLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [distributionApplied, setDistributionApplied] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [liveAccess, setLiveAccess] =
    useState<LivePlayerDistributionAccessResponse | null>(null);
  const [hasRestoredLiveDraft, setHasRestoredLiveDraft] = useState(false);
  const [liveLinkBusy, setLiveLinkBusy] = useState(false);
  const [liveLinkError, setLiveLinkError] = useState("");
  const [liveLinkMessage, setLiveLinkMessage] = useState("");

  const activeSeries = useMemo(
    () =>
      series.filter(
        (item) => item.status === "PLANNED" || item.status === "LIVE",
      ),
    [series],
  );

  const selectedSeries = useMemo(
    () => activeSeries.find((item) => item.id === selectedSeriesId) ?? null,
    [activeSeries, selectedSeriesId],
  );

  const teamA = selectedSeries?.teams.find((team) => team.teamId === teamAId);
  const teamB = selectedSeries?.teams.find((team) => team.teamId === teamBId);

  const playersById = useMemo(
    () => new Map(players.map((player) => [player.id, player])),
    [players],
  );

  const assignedTeamIdsByPlayer = useMemo(() => {
    const result = new Map<number, number[]>();
    Object.entries(rostersByTeam).forEach(([teamIdText, roster]) => {
      const teamId = Number(teamIdText);
      roster.filter((member) => member.active).forEach((member) => {
        const existing = result.get(member.playerId) ?? [];
        existing.push(teamId);
        result.set(member.playerId, existing);
      });
    });
    return result;
  }, [rostersByTeam]);

  const selectedCaptainAId = captainAId ? Number(captainAId) : null;
  const selectedCaptainBId = captainBId ? Number(captainBId) : null;

  const loadRosters = useCallback(async () => {
    if (!selectedSeries) {
      setRostersByTeam({});
      setCaptainsByTeam({});
      return;
    }

    setRostersLoading(true);
    try {
      const [rosterEntries, captainEntries, playerData] = await Promise.all([
        Promise.all(
          selectedSeries.teams.map(async (team) => {
            const roster = await getTeamPlayers(team.teamId);
            return [team.teamId, roster.filter((member) => member.active)] as const;
          }),
        ),
        Promise.all(
          selectedSeries.teams.map(async (team) => {
            const captain = await getTeamCaptain(team.teamId).catch(() => null);
            return [team.teamId, captain] as const;
          }),
        ),
        getPlayers(),
      ]);

      setRostersByTeam(Object.fromEntries(rosterEntries));
      setCaptainsByTeam(Object.fromEntries(captainEntries));
      // Refresh player.team memberships so registration status reflects any
      // team changes made since the page was first opened.
      setPlayers(playerData.filter((player) => player.active));
    } catch (loadError) {
      setError(
        loadError instanceof Error
          ? loadError.message
          : "Unable to load the selected series rosters.",
      );
    } finally {
      setRostersLoading(false);
    }
  }, [selectedSeries]);

  useEffect(() => {
    let cancelled = false;

    async function loadInitialData() {
      setLoading(true);
      setError("");
      try {
        const [seriesData, playerData] = await Promise.all([
          getSeries(),
          getPlayers(),
        ]);
        if (cancelled) return;

        setSeries(seriesData);
        setPlayers(playerData.filter((player) => player.active));

        const choices = seriesData.filter(
          (item) =>
            (item.status === "PLANNED" || item.status === "LIVE") &&
            item.teams.length >= 2,
        );

        if (choices.length > 0) {
          setSelectedSeriesId(choices[0].id);
          setTeamAId(choices[0].teams[0].teamId);
          setTeamBId(choices[0].teams[1].teamId);
        }
      } catch (loadError) {
        if (!cancelled) {
          setError(
            loadError instanceof Error
              ? loadError.message
              : "Unable to load series and players.",
          );
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void loadInitialData();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    void loadRosters();
  }, [loadRosters]);

  useEffect(() => {
    if (permissionsLoading || loading || !canManageLiveLink) return;
    let cancelled = false;

    getLivePlayerDistributionAccess()
      .then((access) => {
        if (cancelled) return;
        setLiveAccess(access);

        const snapshot = access.snapshot;
        if (access.active && snapshot) {
          setSelectedSeriesId(snapshot.seriesId);
          setTeamAId(snapshot.teamAId);
          setTeamBId(snapshot.teamBId);
          setCaptainAId(snapshot.captainAId ? String(snapshot.captainAId) : "");
          setCaptainBId(snapshot.captainBId ? String(snapshot.captainBId) : "");
          setFirstPickSide(snapshot.firstPickSide);
          setPicks(snapshot.picks.map((pick) => ({ ...pick })));
          setDistributionApplied(snapshot.status === "COMPLETED");
          setDistributionListView(snapshot.playerListView ?? "UNREGISTERED");
          setHasRestoredLiveDraft(true);
        }
      })
      .catch((loadError) => {
        if (!cancelled) {
          setLiveLinkError(
            loadError instanceof Error
              ? loadError.message
              : "Unable to load the live distribution link.",
          );
        }
      });

    return () => {
      cancelled = true;
    };
  }, [permissionsLoading, loading, canManageLiveLink]);

  useEffect(() => {
    if (hasRestoredLiveDraft) return;
    setCaptainAId(
      teamAId && captainsByTeam[teamAId]
        ? String(captainsByTeam[teamAId]?.playerId ?? "")
        : "",
    );
  }, [teamAId, captainsByTeam, hasRestoredLiveDraft]);

  useEffect(() => {
    if (hasRestoredLiveDraft) return;
    setCaptainBId(
      teamBId && captainsByTeam[teamBId]
        ? String(captainsByTeam[teamBId]?.playerId ?? "")
        : "",
    );
  }, [teamBId, captainsByTeam, hasRestoredLiveDraft]);

  const isEligibleForTeam = useCallback(
    (playerId: number, teamId: number) => {
      const assignedTeams = assignedTeamIdsByPlayer.get(playerId) ?? [];
      return assignedTeams.length === 0 || assignedTeams.every((id) => id === teamId);
    },
    [assignedTeamIdsByPlayer],
  );

  const captainOptions = useCallback(
    (teamId: number | null, otherCaptainId: number | null) => {
      if (!teamId) return [];
      return players
        .filter(
          (player) =>
            player.active &&
            player.id !== otherCaptainId &&
            !picks.some((pick) => pick.playerId === player.id) &&
            isEligibleForTeam(player.id, teamId),
        )
        .sort((left, right) =>
          left.displayName.localeCompare(right.displayName),
        );
    },
    [isEligibleForTeam, picks, players],
  );

  const remainingPlayers = useMemo(() => {
    const captainIds = new Set(
      [selectedCaptainAId, selectedCaptainBId].filter(
        (id): id is number => id !== null,
      ),
    );
    const pickedIds = new Set(picks.map((pick) => pick.playerId));

    return players
      .filter(
        (player) =>
          player.active &&
          (assignedTeamIdsByPlayer.get(player.id) ?? []).length === 0 &&
          !captainIds.has(player.id) &&
          !pickedIds.has(player.id),
      )
      .sort((left, right) => left.displayName.localeCompare(right.displayName));
  }, [
    assignedTeamIdsByPlayer,
    picks,
    players,
    selectedCaptainAId,
    selectedCaptainBId,
  ]);

  // The public link's remaining-player list is specifically the active
  // players with no active team membership anywhere in this workspace.
  // Exclude captains and staged picks because they already appear in a team
  // roster preview on the public page.
  const publicUnregisteredPlayers = useMemo(() => {
    const captainIds = new Set(
      [selectedCaptainAId, selectedCaptainBId].filter(
        (id): id is number => id !== null,
      ),
    );
    const pickedIds = new Set(picks.map((pick) => pick.playerId));

    return players
      .filter(
        (player) =>
          player.active &&
          (player.teams?.length ?? 0) === 0 &&
          !captainIds.has(player.id) &&
          !pickedIds.has(player.id),
      )
      .sort((left, right) => left.displayName.localeCompare(right.displayName));
  }, [players, picks, selectedCaptainAId, selectedCaptainBId]);

  const availablePlayers = useMemo(
    () =>
      remainingPlayers.filter((player) =>
        player.displayName.toLowerCase().includes(playerSearch.trim().toLowerCase()),
      ),
    [remainingPlayers, playerSearch],
  );

  const teamPlayerLists = useMemo(() => {
    const buildTeamPlayers = (
      teamId: number | null,
      captainId: number | null,
      side: DraftSide,
    ): LivePlayerDistributionTeamPlayer[] => {
      if (!teamId) return [];

      const playersByTeamId = new Map<number, LivePlayerDistributionTeamPlayer>();
      (rostersByTeam[teamId] ?? []).forEach((member) => {
        playersByTeamId.set(member.playerId, {
          playerId: member.playerId,
          playerName: member.displayName,
          category: categoryLabel(playersById.get(member.playerId)?.role),
          jerseyNumber: member.jerseyNumber,
          captain: member.playerId === captainId,
        });
      });

      if (captainId) {
        const existingCaptain = playersByTeamId.get(captainId);
        if (existingCaptain) {
          existingCaptain.captain = true;
        } else {
          const captain = playersById.get(captainId);
          if (captain) {
            playersByTeamId.set(captainId, {
              playerId: captainId,
              playerName: captain.displayName,
              category: categoryLabel(captain.role),
              jerseyNumber: 0,
              captain: true,
            });
          }
        }
      }

      picks
        .filter((pick) => pick.side === side)
        .forEach((pick) => {
          if (!playersByTeamId.has(pick.playerId)) {
            playersByTeamId.set(pick.playerId, {
              playerId: pick.playerId,
              playerName: pick.playerName,
              category: pick.category,
              jerseyNumber: pick.jerseyNumber,
              captain: false,
            });
          }
        });

      return [...playersByTeamId.values()].sort((left, right) => {
        if (left.captain !== right.captain) return left.captain ? -1 : 1;
        return left.playerName.localeCompare(right.playerName);
      });
    };

    return {
      teamAPlayers: buildTeamPlayers(teamAId, selectedCaptainAId, "A"),
      teamBPlayers: buildTeamPlayers(teamBId, selectedCaptainBId, "B"),
    };
  }, [
    teamAId,
    teamBId,
    selectedCaptainAId,
    selectedCaptainBId,
    rostersByTeam,
    playersById,
    picks,
  ]);

  // PlayerResponse.teams is populated from active team memberships by the
  // backend. Use it for registration status across every team, not just the
  // two teams selected for the current series.
  const distributionListPlayers = useMemo(
    () =>
      players
        .filter((player) => player.active)
        .map((player) => {
          const registeredTeams = (player.teams ?? [])
            .map((team) => team.teamName)
            .filter(Boolean);
          return {
            playerId: player.id,
            playerName: player.displayName,
            category: categoryLabel(player.role),
            registeredTeams,
            isRegistered: registeredTeams.length > 0,
          };
        })
        .sort((left, right) => {
          if (left.isRegistered !== right.isRegistered) {
            return left.isRegistered ? -1 : 1;
          }
          return left.playerName.localeCompare(right.playerName);
        }),
    [players],
  );

  const visibleDistributionPlayers =
    distributionListView === "ALL"
      ? distributionListPlayers
      : distributionListPlayers.filter((player) => !player.isRegistered);

  const nextPickSide: DraftSide =
    picks.length % 2 === 0
      ? firstPickSide
      : firstPickSide === "A"
        ? "B"
        : "A";

  const nextPickTeamId = nextPickSide === "A" ? teamAId : teamBId;
  const nextPickTeamName =
    nextPickSide === "A" ? teamA?.teamName : teamB?.teamName;

  const liveSnapshot = useMemo<LivePlayerDistributionSnapshot>(() => ({
    seriesId: selectedSeriesId,
    teamAId,
    teamBId,
    captainAId: selectedCaptainAId,
    captainBId: selectedCaptainBId,
    seriesName: selectedSeries?.name ?? "",
    teamAName: teamA?.teamName ?? "",
    teamBName: teamB?.teamName ?? "",
    captainAName: selectedCaptainAId
      ? playersById.get(selectedCaptainAId)?.displayName ?? ""
      : "",
    captainBName: selectedCaptainBId
      ? playersById.get(selectedCaptainBId)?.displayName ?? ""
      : "",
    firstPickSide,
    nextPickSide,
    status: distributionApplied ? "COMPLETED" : "LIVE",
    playerListView: distributionListView,
    picks: picks.map((pick) => ({
      pickNumber: pick.pickNumber,
      side: pick.side,
      teamId: pick.teamId,
      playerId: pick.playerId,
      playerName: pick.playerName,
      category: pick.category,
      jerseyNumber: pick.jerseyNumber,
    })),
    remainingPlayers: publicUnregisteredPlayers.map((player) => ({
      playerId: player.id,
      playerName: player.displayName,
      category: categoryLabel(player.role),
    })),
    teamAPlayers: teamPlayerLists.teamAPlayers,
    teamBPlayers: teamPlayerLists.teamBPlayers,
  }), [
    selectedSeriesId,
    teamAId,
    teamBId,
    selectedCaptainAId,
    selectedCaptainBId,
    selectedSeries,
    teamA,
    teamB,
    playersById,
    firstPickSide,
    nextPickSide,
    distributionApplied,
    distributionListView,
    picks,
    publicUnregisteredPlayers,
    teamPlayerLists,
  ]);

  useEffect(() => {
    const token = liveAccess?.active ? liveAccess.accessToken : null;
    if (!canManageLiveLink || !token || loading || rostersLoading) return;

    const timeoutId = window.setTimeout(() => {
      updateLivePlayerDistribution(token, liveSnapshot)
        .then((access) => {
          setLiveAccess((current) =>
            current?.accessToken === token ? access : current,
          );
          setLiveLinkError("");
        })
        .catch((saveError) => {
          setLiveLinkError(
            saveError instanceof Error
              ? saveError.message
              : "Unable to update the live spectator view.",
          );
        });
    }, 500);

    return () => window.clearTimeout(timeoutId);
  }, [canManageLiveLink, liveAccess?.active, liveAccess?.accessToken, loading, rostersLoading, liveSnapshot]);

  const nextJerseyNumber = useCallback(
    (targetTeamId: number, side: DraftSide, includePicks: DraftPick[]) => {
      const used = new Set<number>();
      (rostersByTeam[targetTeamId] ?? []).forEach((member) => {
        if (member.jerseyNumber > 0) used.add(member.jerseyNumber);
      });

      const captainId = side === "A" ? selectedCaptainAId : selectedCaptainBId;
      const captainAlreadyOnTeam = (rostersByTeam[targetTeamId] ?? []).some(
        (member) => member.playerId === captainId,
      );

      if (captainId && !captainAlreadyOnTeam) {
        let captainNumber = 1;
        while (used.has(captainNumber)) captainNumber += 1;
        used.add(captainNumber);
      }

      includePicks
        .filter((pick) => pick.teamId === targetTeamId)
        .forEach((pick) => {
          if (pick.jerseyNumber > 0) used.add(pick.jerseyNumber);
        });

      let next = 1;
      while (used.has(next)) next += 1;
      return next;
    },
    [rostersByTeam, selectedCaptainAId, selectedCaptainBId],
  );

  const resetDraft = () => {
    setPicks([]);
    setNextPlayerId("");
    setPlayerSearch("");
    setDistributionApplied(false);
    setError("");
    setSuccess("");
  };

  const handleSeriesChange = (value: string) => {
    const id = Number(value);
    const nextSeries = activeSeries.find((item) => item.id === id);
    setHasRestoredLiveDraft(false);
    setSelectedSeriesId(Number.isFinite(id) ? id : null);
    setTeamAId(nextSeries?.teams[0]?.teamId ?? null);
    setTeamBId(nextSeries?.teams[1]?.teamId ?? null);
    setCaptainAId("");
    setCaptainBId("");
    setFirstPickSide("A");
    resetDraft();
  };

  const handleTeamAChange = (value: string) => {
    const id = Number(value);
    setHasRestoredLiveDraft(false);
    setTeamAId(Number.isFinite(id) ? id : null);
    if (id === teamBId) setTeamBId(null);
    resetDraft();
  };

  const handleTeamBChange = (value: string) => {
    const id = Number(value);
    setHasRestoredLiveDraft(false);
    setTeamBId(Number.isFinite(id) ? id : null);
    resetDraft();
  };

  const handleStartLiveLink = async () => {
    if (!canManageLiveLink || rostersLoading) return;
    setLiveLinkBusy(true);
    setLiveLinkError("");
    setLiveLinkMessage("");
    try {
      const access = await startLivePlayerDistribution(liveSnapshot);
      setLiveAccess(access);
      setLiveLinkMessage("Live spectator link created. It will update as you make picks.");
    } catch (linkError) {
      setLiveLinkError(
        linkError instanceof Error
          ? linkError.message
          : "Unable to create the live distribution link.",
      );
    } finally {
      setLiveLinkBusy(false);
    }
  };

  const handleRevokeLiveLink = async () => {
    if (!canManageLiveLink) return;
    setLiveLinkBusy(true);
    setLiveLinkError("");
    setLiveLinkMessage("");
    try {
      await revokeLivePlayerDistribution();
      setLiveAccess({
        active: false,
        accessToken: null,
        updatedAt: null,
        snapshot: null,
      });
      setLiveLinkMessage("The live distribution link has been revoked.");
    } catch (linkError) {
      setLiveLinkError(
        linkError instanceof Error
          ? linkError.message
          : "Unable to revoke the live distribution link.",
      );
    } finally {
      setLiveLinkBusy(false);
    }
  };

  const handleCopyLiveLink = async () => {
    const token = liveAccess?.accessToken;
    if (!token) return;
    const url = window.location.origin +
      "/player-distribution/live/" + encodeURIComponent(token);
    try {
      await navigator.clipboard.writeText(url);
      setLiveLinkMessage("Live distribution link copied.");
      setLiveLinkError("");
    } catch {
      setLiveLinkError("Clipboard access was unavailable. Copy this link: " + url);
    }
  };

  const handleAddPick = () => {
    setError("");
    setSuccess("");

    if (!canEditTeams) {
      setError("You need Teams edit permission to manage player distribution.");
      return;
    }
    if (!teamAId || !teamBId || teamAId === teamBId) {
      setError("Select two different teams from the same series.");
      return;
    }
    if (!selectedCaptainAId || !selectedCaptainBId) {
      setError("Select a captain for both teams before making draft picks.");
      return;
    }
    if (selectedCaptainAId === selectedCaptainBId) {
      setError("The same player cannot captain both teams.");
      return;
    }
    if (!nextPlayerId) {
      setError("Select a player for the next pick.");
      return;
    }

    const playerId = Number(nextPlayerId);
    const player = playersById.get(playerId);
    if (!player || !availablePlayers.some((item) => item.id === playerId)) {
      setError("That player is no longer available. Refresh the roster and choose another player.");
      return;
    }

    const targetTeamId = nextPickTeamId;
    if (!targetTeamId) {
      setError("Choose both teams before making draft picks.");
      return;
    }

    const pick: DraftPick = {
      pickNumber: picks.length + 1,
      side: nextPickSide,
      teamId: targetTeamId,
      playerId: player.id,
      playerName: player.displayName,
      category: categoryLabel(player.role),
      jerseyNumber: nextJerseyNumber(targetTeamId, nextPickSide, picks),
    };

    setPicks((current) => [...current, pick]);
    setNextPlayerId("");
    setSuccess(
      "Pick " + pick.pickNumber + " added to " +
        (nextPickSide === "A" ? teamA?.teamName : teamB?.teamName) + ".",
    );
    setDistributionApplied(false);
  };

  const updatePickJersey = (pickNumber: number, value: string) => {
    const jerseyNumber = Number(value);
    setPicks((current) =>
      current.map((pick) =>
        pick.pickNumber === pickNumber
          ? { ...pick, jerseyNumber: Number.isFinite(jerseyNumber) ? jerseyNumber : 0 }
          : pick,
      ),
    );
  };

  const validateJerseyNumbers = () => {
    for (const side of ["A", "B"] as DraftSide[]) {
      const targetTeamId = side === "A" ? teamAId : teamBId;
      const captainId = side === "A" ? selectedCaptainAId : selectedCaptainBId;
      if (!targetTeamId || !captainId) return "Both team captains are required.";

      const used = new Set<number>();
      (rostersByTeam[targetTeamId] ?? []).forEach((member) => {
        if (member.jerseyNumber > 0) used.add(member.jerseyNumber);
      });

      const captainAlreadyOnTeam = (rostersByTeam[targetTeamId] ?? []).some(
        (member) => member.playerId === captainId,
      );
      if (!captainAlreadyOnTeam) {
        let number = 1;
        while (used.has(number)) number += 1;
        used.add(number);
      }

      for (const pick of picks.filter((item) => item.side === side)) {
        if (!Number.isInteger(pick.jerseyNumber) || pick.jerseyNumber < 1) {
          return "Enter a valid jersey number for " + pick.playerName + ".";
        }
        if (used.has(pick.jerseyNumber)) {
          return "Jersey number " + pick.jerseyNumber + " is duplicated for " +
            (side === "A" ? teamA?.teamName : teamB?.teamName) + ".";
        }
        used.add(pick.jerseyNumber);
      }
    }
    return "";
  };

  const handleApplyDistribution = async () => {
    setError("");
    setSuccess("");

    if (!canEditTeams) {
      setError("You need Teams edit permission to apply this distribution.");
      return;
    }
    if (!teamAId || !teamBId || teamAId === teamBId) {
      setError("Select two different teams from the same series.");
      return;
    }
    if (!selectedCaptainAId || !selectedCaptainBId) {
      setError("Select a captain for both teams.");
      return;
    }
    if (selectedCaptainAId === selectedCaptainBId) {
      setError("The same player cannot captain both teams.");
      return;
    }
    if (picks.length === 0) {
      setError("Add at least one player pick before applying the distribution.");
      return;
    }

    const jerseyError = validateJerseyNumbers();
    if (jerseyError) {
      setError(jerseyError);
      return;
    }

    const totalAssignments = 2 + picks.length;
    let appliedAssignments = 0;
    let workingRosters = Object.fromEntries(
      Object.entries(rostersByTeam).map(([id, roster]) => [id, [...roster]]),
    ) as Record<number, TeamRosterPlayerResponse[]>;

    setSaving(true);
    try {
      const captainAssignments = [
        { teamId: teamAId, playerId: selectedCaptainAId, side: "A" as DraftSide },
        { teamId: teamBId, playerId: selectedCaptainBId, side: "B" as DraftSide },
      ];

      for (const captain of captainAssignments) {
        const roster = workingRosters[captain.teamId] ?? [];
        const existingMember = roster.find(
          (member) => member.playerId === captain.playerId,
        );

        if (!existingMember) {
          const usedNumbers = new Set(roster.map((member) => member.jerseyNumber));
          let jerseyNumber = 1;
          while (usedNumbers.has(jerseyNumber)) jerseyNumber += 1;
          await addPlayerToTeam(captain.teamId, captain.playerId, { jerseyNumber });
          const player = playersById.get(captain.playerId);
          if (player) {
            roster.push({
              teamPlayerId: -captain.playerId,
              playerId: captain.playerId,
              displayName: player.displayName,
              jerseyNumber,
              joinedAt: new Date().toISOString(),
              leftAt: null,
              active: true,
            });
          }
          workingRosters[captain.teamId] = roster;
        }

        await setTeamCaptain(captain.teamId, captain.playerId);
        appliedAssignments += 1;
      }

      for (const pick of picks) {
        const targetRoster = workingRosters[pick.teamId] ?? [];
        if (targetRoster.some((member) => member.playerId === pick.playerId)) {
          appliedAssignments += 1;
          continue;
        }

        const assignedElsewhere = Object.entries(workingRosters).some(
          ([id, roster]) =>
            Number(id) !== pick.teamId &&
            roster.some((member) => member.playerId === pick.playerId),
        );
        if (assignedElsewhere) {
          throw new Error(
            pick.playerName + " is already assigned to another team in this series.",
          );
        }

        await addPlayerToTeam(pick.teamId, pick.playerId, {
          jerseyNumber: pick.jerseyNumber,
        });

        const player = playersById.get(pick.playerId);
        if (player) {
          targetRoster.push({
            teamPlayerId: -pick.playerId,
            playerId: pick.playerId,
            displayName: player.displayName,
            jerseyNumber: pick.jerseyNumber,
            joinedAt: new Date().toISOString(),
            leftAt: null,
            active: true,
          });
        }
        workingRosters[pick.teamId] = targetRoster;
        appliedAssignments += 1;
      }

      setDistributionApplied(true);
      setSuccess(
        "Distribution applied successfully. Both captains and " +
          picks.length + " alternating player picks are now assigned to the teams.",
      );
      await loadRosters();
    } catch (applyError) {
      setError(
        "Applied " + appliedAssignments + " of " + totalAssignments +
          " assignments before the following issue: " +
          (applyError instanceof Error ? applyError.message : "Unable to apply the distribution.") +
          " Refresh the rosters and retry; already assigned players will be skipped.",
      );
      await loadRosters();
    } finally {
      setSaving(false);
    }
  };

  if (permissionsLoading || loading) {
    return (
      <div className="flex min-h-64 items-center justify-center">
        <p className="text-sm text-gray-500 dark:text-gray-400">
          Loading player distribution...
        </p>
      </div>
    );
  }

  if (activeSeries.filter((item) => item.teams.length >= 2).length === 0) {
    return (
      <div className="space-y-4">
        <div>
          <h1 className="text-2xl font-semibold text-gray-800 dark:text-white/90">
            Player Distribution
          </h1>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Distribute players alternately between two teams in a series.
          </p>
        </div>
        <div className="rounded-xl border border-dashed border-gray-300 p-8 text-center dark:border-gray-700">
          <p className="text-sm font-medium text-gray-700 dark:text-gray-300">
            No planned or live series with at least two teams was found.
          </p>
          <p className="mt-2 text-sm text-gray-500 dark:text-gray-400">
            Create a series and add at least two teams before starting a player draft.
          </p>
        </div>
      </div>
    );
  }

  const captainAOptions = captainOptions(teamAId, selectedCaptainBId);
  const captainBOptions = captainOptions(teamBId, selectedCaptainAId);

  const renderTeamRoster = (side: DraftSide) => {
    const targetTeamId = side === "A" ? teamAId : teamBId;
    const team = side === "A" ? teamA : teamB;
    const captainId = side === "A" ? selectedCaptainAId : selectedCaptainBId;
    const roster = targetTeamId ? rostersByTeam[targetTeamId] ?? [] : [];
    const captainAlreadyOnTeam = roster.some(
      (member) => member.playerId === captainId,
    );
    const stagedPicks = distributionApplied
      ? []
      : picks.filter((pick) => pick.side === side);
    const projectedCount =
      roster.length + (captainId && !captainAlreadyOnTeam ? 1 : 0) + stagedPicks.length;

    return (
      <div className="rounded-xl border border-gray-200 bg-white p-4 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="flex items-start justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-gray-400">
              Team {side}
            </p>
            <h3 className="mt-1 text-base font-semibold text-gray-800 dark:text-white/90">
              {team?.teamName ?? "Select a team"}
            </h3>
          </div>
          <div className="rounded-lg bg-brand-50 px-3 py-2 text-right dark:bg-brand-500/10">
            <p className="text-lg font-semibold text-brand-600 dark:text-brand-400">
              {projectedCount}
            </p>
            <p className="text-[11px] text-brand-600 dark:text-brand-400">
              Projected players
            </p>
          </div>
        </div>

        <div className="mt-3 space-y-2">
          {captainId && (
            <div className="flex items-center justify-between rounded-lg bg-amber-50 px-3 py-2 dark:bg-amber-500/10">
              <div>
                <p className="text-sm font-medium text-gray-800 dark:text-white/90">
                  {playersById.get(captainId)?.displayName ?? "Selected captain"}
                </p>
                <p className="text-xs text-amber-700 dark:text-amber-300">
                  Captain · {categoryLabel(playersById.get(captainId)?.role)}
                </p>
              </div>
              <span className="text-xs font-semibold text-amber-700 dark:text-amber-300">
                CAPTAIN
              </span>
            </div>
          )}

          {roster.map((member) => (
            <div
              key={member.teamPlayerId}
              className="flex items-center justify-between gap-3 rounded-lg border border-gray-100 px-3 py-2 dark:border-gray-800"
            >
              <div className="min-w-0">
                <p className="truncate text-sm font-medium text-gray-800 dark:text-white/90">
                  {member.displayName}
                </p>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  {categoryLabel(playersById.get(member.playerId)?.role)}
                  {captainId === member.playerId ? " · Captain" : ""}
                </p>
              </div>
              <span className="shrink-0 text-xs text-gray-500 dark:text-gray-400">
                #{member.jerseyNumber}
              </span>
            </div>
          ))}

          {stagedPicks.map((pick) => (
            <div
              key={pick.pickNumber}
              className="flex items-center justify-between gap-3 rounded-lg border border-dashed border-brand-300 px-3 py-2 dark:border-brand-500/40"
            >
              <div className="min-w-0">
                <p className="truncate text-sm font-medium text-gray-800 dark:text-white/90">
                  {pick.pickNumber}. {pick.playerName}
                </p>
                <p className="text-xs text-gray-500 dark:text-gray-400">
                  Draft pick · {pick.category}
                </p>
              </div>
              <span className="shrink-0 text-xs text-brand-600 dark:text-brand-400">
                #{pick.jerseyNumber}
              </span>
            </div>
          ))}

          {roster.length === 0 && !captainId && stagedPicks.length === 0 && (
            <p className="rounded-lg border border-dashed border-gray-200 px-3 py-5 text-center text-sm text-gray-400 dark:border-gray-800">
              No players assigned yet.
            </p>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-semibold text-gray-800 dark:text-white/90">
            Player Distribution
          </h1>
          <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
            Draft players alternately between two teams and apply the final rosters to a series.
          </p>
        </div>
        <div className="rounded-lg border border-brand-200 bg-brand-50 px-3 py-2 text-xs text-brand-700 dark:border-brand-500/20 dark:bg-brand-500/10 dark:text-brand-300">
          A → B → A → B
        </div>
      </div>

      {canManageLiveLink && (
        <section className="rounded-xl border border-red-200 bg-white p-5 dark:border-red-500/20 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span className={"h-2.5 w-2.5 rounded-full " + (liveAccess?.active ? "bg-red-500" : "bg-gray-300")} />
                <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
                  Live Distribution Link
                </h2>
                {liveAccess?.active && (
                  <span className="rounded-full bg-red-50 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-red-600 dark:bg-red-500/10 dark:text-red-400">
                    Live
                  </span>
                )}
              </div>
              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Share a read-only link so spectators can see both team squads and players still available as the draft progresses.
              </p>
              {liveAccess?.active && liveAccess.accessToken && (
                <p className="mt-2 break-all text-xs text-gray-500 dark:text-gray-400">
                  {window.location.origin}/player-distribution/live/{liveAccess.accessToken}
                </p>
              )}
              {liveLinkError && (
                <p className="mt-2 text-xs text-error-600 dark:text-error-400">
                  {liveLinkError}
                </p>
              )}
              {liveLinkMessage && (
                <p className="mt-2 text-xs text-success-700 dark:text-success-300">
                  {liveLinkMessage}
                </p>
              )}
            </div>
            <div className="flex shrink-0 flex-wrap gap-2">
              {liveAccess?.active ? (
                <>
                  <button
                    type="button"
                    className={secondaryButtonClass}
                    onClick={handleCopyLiveLink}
                    disabled={liveLinkBusy}
                  >
                    Copy live link
                  </button>
                  <button
                    type="button"
                    className="inline-flex h-10 items-center justify-center rounded-lg border border-error-300 px-4 text-sm font-medium text-error-600 transition hover:bg-error-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-error-500/30 dark:text-error-400 dark:hover:bg-error-500/10"
                    onClick={handleRevokeLiveLink}
                    disabled={liveLinkBusy}
                  >
                    {liveLinkBusy ? "Please wait..." : "Revoke link"}
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  className={primaryButtonClass}
                  onClick={handleStartLiveLink}
                  disabled={liveLinkBusy || rostersLoading || !selectedSeriesId || !teamAId || !teamBId || !selectedCaptainAId || !selectedCaptainBId}
                >
                  {liveLinkBusy ? "Creating link..." : rostersLoading ? "Loading rosters..." : "Start live link"}
                </button>
              )}
            </div>
          </div>
          <p className="mt-3 text-[11px] text-gray-400">
            The link is public to anyone who has it. It shows both current team squads and the remaining available players. Public data contains display names, categories, captain labels and jersey numbers only; player IDs and pick history are not shared. The link can be revoked here at any time.
          </p>
        </section>
      )}

      {error && (
        <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">
          {error}
        </div>
      )}
      {success && (
        <div className="rounded-xl border border-success-200 bg-success-50 p-4 text-sm text-success-700 dark:border-success-500/20 dark:bg-success-500/10 dark:text-success-300">
          {success}
        </div>
      )}

      {!canEditTeams && (
        <div className="rounded-xl border border-warning-200 bg-warning-50 p-4 text-sm text-warning-700 dark:border-warning-500/20 dark:bg-warning-500/10 dark:text-warning-300">
          You have view access to teams only. Teams edit permission is required to prepare and apply a distribution.
        </div>
      )}

      <section className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="mb-4">
          <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
            1. Select series and teams
          </h2>
          <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
            Only players not already assigned to another team in this series are available for drafting.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Series
            </label>
            <select
              className={inputClass}
              value={selectedSeriesId ?? ""}
              onChange={(event) => handleSeriesChange(event.target.value)}
              disabled={!canEditTeams || rostersLoading || saving}
            >
              {activeSeries
                .filter((item) => item.teams.length >= 2)
                .map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.name}
                  </option>
                ))}
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Team A
            </label>
            <select
              className={inputClass}
              value={teamAId ?? ""}
              onChange={(event) => handleTeamAChange(event.target.value)}
              disabled={!canEditTeams || rostersLoading || saving}
            >
              <option value="">Select Team A</option>
              {selectedSeries?.teams.map((team) => (
                <option key={team.teamId} value={team.teamId}>
                  {team.teamName}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Team B
            </label>
            <select
              className={inputClass}
              value={teamBId ?? ""}
              onChange={(event) => handleTeamBChange(event.target.value)}
              disabled={!canEditTeams || rostersLoading || saving}
            >
              <option value="">Select Team B</option>
              {selectedSeries?.teams
                .filter((team) => team.teamId !== teamAId)
                .map((team) => (
                  <option key={team.teamId} value={team.teamId}>
                    {team.teamName}
                  </option>
                ))}
            </select>
          </div>
        </div>

        {rostersLoading && (
          <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">
            Loading current team rosters...
          </p>
        )}
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="mb-4">
          <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
            2. Confirm team captains
          </h2>
          <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
            Captains are automatically assigned first and are excluded from the available-player list.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              {teamA?.teamName ?? "Team A"} captain
            </label>
            <select
              className={inputClass}
              value={captainAId}
              onChange={(event) => {
                setCaptainAId(event.target.value);
                setPicks([]);
                setDistributionApplied(false);
                setSuccess("");
              }}
              disabled={!canEditTeams || !teamAId || rostersLoading || saving}
            >
              <option value="">Select captain</option>
              {captainAOptions.map((player) => (
                <option key={player.id} value={player.id}>
                  {player.displayName} · {categoryLabel(player.role)}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              {teamB?.teamName ?? "Team B"} captain
            </label>
            <select
              className={inputClass}
              value={captainBId}
              onChange={(event) => {
                setCaptainBId(event.target.value);
                setPicks([]);
                setDistributionApplied(false);
                setSuccess("");
              }}
              disabled={!canEditTeams || !teamBId || rostersLoading || saving}
            >
              <option value="">Select captain</option>
              {captainBOptions.map((player) => (
                <option key={player.id} value={player.id}>
                  {player.displayName} · {categoryLabel(player.role)}
                </option>
              ))}
            </select>
          </div>
        </div>
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="mb-4 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
              3. Make alternating picks
            </h2>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Every selected player is removed from the available list immediately.
            </p>
          </div>
          <div className="rounded-lg bg-brand-50 px-3 py-2 text-sm font-semibold text-brand-700 dark:bg-brand-500/10 dark:text-brand-300">
            Next pick: Team {nextPickSide}
            {nextPickTeamName ? " · " + nextPickTeamName : ""}
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-[1fr_1fr_auto]">
          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              First pick goes to
            </label>
            <select
              className={inputClass}
              value={firstPickSide}
              onChange={(event) => {
                setFirstPickSide(event.target.value as DraftSide);
                setPicks([]);
                setSuccess("");
                setDistributionApplied(false);
              }}
              disabled={!canEditTeams || picks.length > 0 || saving}
            >
              <option value="A">Team A · {teamA?.teamName ?? "Not selected"}</option>
              <option value="B">Team B · {teamB?.teamName ?? "Not selected"}</option>
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
              Available players · {availablePlayers.length} shown
            </label>
            <input
              type="search"
              className={inputClass + " mb-2"}
              value={playerSearch}
              onChange={(event) => {
                setPlayerSearch(event.target.value);
                setNextPlayerId("");
              }}
              placeholder="Search players by name"
              disabled={!canEditTeams || saving}
            />
            <select
              className={inputClass}
              value={nextPlayerId}
              onChange={(event) => setNextPlayerId(event.target.value)}
              disabled={!canEditTeams || !teamAId || !teamBId || !selectedCaptainAId || !selectedCaptainBId || availablePlayers.length === 0 || saving}
            >
              <option value="">Select a player</option>
              {availablePlayers.map((player) => (
                <option key={player.id} value={player.id}>
                  {player.displayName} · {categoryLabel(player.role)}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-end">
            <button
              type="button"
              className={primaryButtonClass + " w-full"}
              onClick={handleAddPick}
              disabled={!canEditTeams || !nextPlayerId || !teamAId || !teamBId || !selectedCaptainAId || !selectedCaptainBId || saving || distributionApplied}
            >
              Add Pick
            </button>
          </div>
        </div>

        {availablePlayers.length === 0 && (
          <p className="mt-3 text-xs text-gray-500 dark:text-gray-400">
            No unassigned players remain for this series.
          </p>
        )}

        <div className="mt-5">
          <div className="mb-2 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-gray-800 dark:text-white/90">
              Draft pick log
            </h3>
            <span className="text-xs text-gray-500 dark:text-gray-400">
              {picks.length} picks recorded
            </span>
          </div>

          {picks.length === 0 ? (
            <div className="rounded-lg border border-dashed border-gray-300 px-4 py-8 text-center text-sm text-gray-400 dark:border-gray-700">
              Your alternating player picks will appear here.
            </div>
          ) : (
            <div className="overflow-x-auto rounded-lg border border-gray-200 dark:border-gray-800">
              <table className="w-full min-w-[620px] text-left text-sm">
                <thead className="bg-gray-50 text-xs uppercase text-gray-500 dark:bg-white/[0.03] dark:text-gray-400">
                  <tr>
                    <th className="px-3 py-3">Pick</th>
                    <th className="px-3 py-3">Team</th>
                    <th className="px-3 py-3">Player</th>
                    <th className="px-3 py-3">Category</th>
                    <th className="px-3 py-3">Jersey no.</th>
                    <th className="px-3 py-3">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100 dark:divide-gray-800">
                  {picks.map((pick) => (
                    <tr key={pick.pickNumber}>
                      <td className="px-3 py-3 font-medium text-gray-700 dark:text-gray-300">
                        {pick.pickNumber}
                      </td>
                      <td className="px-3 py-3 text-gray-700 dark:text-gray-300">
                        Team {pick.side}
                      </td>
                      <td className="px-3 py-3 font-medium text-gray-800 dark:text-white/90">
                        {pick.playerName}
                      </td>
                      <td className="px-3 py-3 text-gray-500 dark:text-gray-400">
                        {pick.category}
                      </td>
                      <td className="px-3 py-3">
                        <input
                          type="number"
                          min="1"
                          max="999"
                          value={pick.jerseyNumber || ""}
                          onChange={(event) => updatePickJersey(pick.pickNumber, event.target.value)}
                          disabled={!canEditTeams || saving || distributionApplied}
                          className="h-9 w-24 rounded-lg border border-gray-300 bg-transparent px-2 text-sm text-gray-800 outline-none focus:border-brand-500 dark:border-gray-700 dark:text-white/90"
                        />
                      </td>
                      <td className="px-3 py-3">
                        <button
                          type="button"
                          className="text-xs font-medium text-error-600 hover:underline disabled:opacity-50 dark:text-error-400"
                          onClick={() => {
                            setPicks((current) => current.slice(0, -1));
                            setDistributionApplied(false);
                            setSuccess("");
                          }}
                          disabled={!canEditTeams || saving || distributionApplied || pick.pickNumber !== picks.length}
                        >
                          Undo last
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </section>

      <section className="space-y-4">
        <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
              4. Preview team rosters
            </h2>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              Existing members, selected captains and staged picks are shown together.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              className={secondaryButtonClass}
              onClick={() => void loadRosters()}
              disabled={rostersLoading || saving}
            >
              Refresh rosters
            </button>
            <button
              type="button"
              className={secondaryButtonClass}
              onClick={resetDraft}
              disabled={saving || (picks.length === 0 && !distributionApplied)}
            >
              Reset picks
            </button>
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
          {renderTeamRoster("A")}
          {renderTeamRoster("B")}
        </div>
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
              Player registration
            </h2>
            <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
              View only players without an active team membership, or include every active player and their registered teams.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <label
              htmlFor="admin-player-distribution-list-filter"
              className="text-xs font-semibold text-gray-600 dark:text-gray-300"
            >
              Show
            </label>
            <select
              id="admin-player-distribution-list-filter"
              value={distributionListView}
              onChange={(event) =>
                setDistributionListView(
                  event.target.value as "UNREGISTERED" | "ALL",
                )
              }
              className={inputClass + " h-10 w-auto min-w-[190px]"}
            >
              <option value="UNREGISTERED">Unregistered players</option>
              <option value="ALL">All players</option>
            </select>
            <button
              type="button"
              aria-expanded={isDistributionListExpanded}
              aria-controls="admin-distribution-players-list"
              onClick={() =>
                setIsDistributionListExpanded((expanded) => !expanded)
              }
              className={secondaryButtonClass}
            >
              {isDistributionListExpanded ? "Close View" : "Open View"}
            </button>
            <span className="rounded-full bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-700 dark:bg-amber-500/10 dark:text-amber-300">
              {visibleDistributionPlayers.length}{" "}
              {distributionListView === "ALL" ? "total players" : "unregistered"}
            </span>
          </div>
        </div>

        {visibleDistributionPlayers.length === 0 ? (
          <div className="mt-4 rounded-lg border border-dashed border-gray-300 px-4 py-8 text-center text-sm text-gray-400 dark:border-gray-700">
            {distributionListView === "ALL"
              ? "No active players are available."
              : "All active players are registered with a team."}
          </div>
        ) : isDistributionListExpanded ? (
          <ul
            id="admin-distribution-players-list"
            className="mt-4 grid gap-2 sm:grid-cols-2 lg:grid-cols-3"
          >
            {visibleDistributionPlayers.map((player, index) => (
              <li
                key={player.playerId}
                className="flex min-w-0 items-center gap-3 rounded-lg border border-gray-100 px-3 py-3 dark:border-gray-800"
              >
                <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gray-100 text-xs font-bold text-gray-600 dark:bg-gray-800 dark:text-gray-300">
                  {index + 1}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold text-gray-800 dark:text-white/90">
                    {player.playerName}
                  </p>
                  <p className="text-xs text-gray-500 dark:text-gray-400">
                    {player.category}
                  </p>
                </div>
                <div className="ml-auto flex max-w-[45%] shrink-0 flex-col items-end gap-1">
                  {player.isRegistered ? (
                    <>
                      <span className="rounded-full bg-green-50 px-2 py-1 text-[10px] font-semibold uppercase text-green-700 dark:bg-green-500/10 dark:text-green-300">
                        Registered
                      </span>
                      <p className="text-right text-[10px] text-gray-500 dark:text-gray-400">
                        {player.registeredTeams.join(", ")}
                      </p>
                    </>
                  ) : (
                    <span className="rounded-full bg-amber-50 px-2 py-1 text-[10px] font-semibold uppercase text-amber-700 dark:bg-amber-500/10 dark:text-amber-300">
                      Not registered
                    </span>
                  )}
                </div>
              </li>
            ))}
          </ul>
        ) : (
          <p
            id="admin-distribution-players-list"
            className="mt-4 rounded-lg bg-gray-50 px-4 py-3 text-sm text-gray-500 dark:bg-gray-800/60 dark:text-gray-400"
          >
            Player list is hidden. Select Open View to display the players.
          </p>
        )}
      </section>

      <section className="rounded-xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-base font-semibold text-gray-800 dark:text-white/90">
              5. Apply distribution
            </h2>
            <p className="mt-1 max-w-2xl text-xs text-gray-500 dark:text-gray-400">
              Applying adds missing players to the selected team rosters, assigns the chosen captains and keeps the saved team memberships in CricketLocal.
            </p>
          </div>
          <button
            type="button"
            className={primaryButtonClass}
            onClick={handleApplyDistribution}
            disabled={!canEditTeams || saving || distributionApplied || picks.length === 0 || !selectedCaptainAId || !selectedCaptainBId || !teamAId || !teamBId || rostersLoading}
          >
            {saving ? "Applying..." : distributionApplied ? "Distribution Applied" : "Apply to Teams"}
          </button>
        </div>
        {distributionApplied && (
          <p className="mt-3 text-xs text-success-700 dark:text-success-300">
            The team memberships are saved. Use Reset picks to prepare another distribution for these teams.
          </p>
        )}
      </section>
    </div>
  );
}
