import { usePermissions } from "../context/PermissionContext";
import { useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router";
import PageBreadcrumb from "../components/common/PageBreadCrumb";
import PageMeta from "../components/common/PageMeta";
import PlayerAwardManager from "../components/PlayerAwardManager";
import Badge from "../components/ui/badge/Badge";
import Button from "../components/ui/button/Button";
import {
  addPlayerToMatch,
  finalizePlayingXI,
  getFinalizedPlayingXI,
  replaceMatchPlayer,
  getMatchById,
  getMatchLineup,
  getMatchInnings,
  startMatchInnings,
  generateScoreOperatorAccess,
  revokeScoreOperatorAccess,
  generateScoreDisplayAccess,
  revokeScoreDisplayAccess,
  type GenerateScoreOperatorAccessResponse,
  type GenerateScoreDisplayAccessResponse,
} from "../api/matchesApi";
import { getPlayers } from "../api/playersApi";
import type {
  InningsResponse,
  MatchLineupResponse,
  MatchResponse,
  PlayerResponse,
  PlayingXIResponse,
} from "../api/types";
import {
  getToss,
  recordToss,
  type TossResponse,
  type TossDecision,
} from "../api/tossApi";

type TeamState = {
  teamId: number;
  teamName: string;
  shortName: string;
};

type DuplicateSquadPlayer = {
  playerId: number;
  playerName: string;
  teamNames: string[];
};

export default function MatchPreparation() {
  const { matchId } = useParams<{ matchId: string }>();
  const numericMatchId = Number(matchId);
  const { hasPermission, loading: permissionsLoading } = usePermissions();

  const canViewMatchPreparation =
    hasPermission("MATCHES", "VIEW") &&
    hasPermission("PLAYERS", "VIEW") &&
    hasPermission("MATCH_PREPARATION", "VIEW");

  const canViewLiveScoring = hasPermission("LIVE_SCORING", "VIEW");
  const canEditMatchPreparation = hasPermission("MATCH_PREPARATION", "EDIT");
  const canCreateInnings = hasPermission("LIVE_SCORING", "CREATE");

  const canEditOperatorAccess = hasPermission("MATCH_CENTER", "EDIT");
  const canDeleteOperatorAccess = hasPermission("MATCH_CENTER", "DELETE");

  const canEditDisplayAccess = hasPermission("SCORECARDS", "EDIT");
  const canDeleteDisplayAccess = hasPermission("SCORECARDS", "DELETE");
  const [match, setMatch] = useState<MatchResponse | null>(null);
  const [players, setPlayers] = useState<PlayerResponse[]>([]);
  const [lineup, setLineup] = useState<MatchLineupResponse[]>([]);
  const [finalized, setFinalized] = useState<
    Record<number, PlayingXIResponse | null>
  >({});

  const [captains, setCaptains] = useState<Record<number, number | "">>(
    {},
  );
  const [wicketKeepers, setWicketKeepers] = useState<
    Record<number, number | "">
  >({});

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [scheduleWarnings, setScheduleWarnings] = useState<string[]>([]);
  const [savingPlayer, setSavingPlayer] = useState<number | null>(null);
  const [replacementOut, setReplacementOut] = useState<Record<number, number | "">>({});
  const [replacementIn, setReplacementIn] = useState<Record<number, number | "">>({});
  const [replacingTeam, setReplacingTeam] = useState<number | null>(null);
  const [finalizingTeam, setFinalizingTeam] = useState<number | null>(null);
  const [toss, setToss] = useState<TossResponse | null>(null);
  const [tossWinnerId, setTossWinnerId] = useState<number | "">("");
  const [tossDecision, setTossDecision] = useState<TossDecision | "">("");
  const [recordingToss, setRecordingToss] = useState(false);
  const [startingInnings, setStartingInnings] = useState(false);
  const [operatorAccess, setOperatorAccess] =
    useState<GenerateScoreOperatorAccessResponse | null>(null);
  const [generatingOperatorAccess, setGeneratingOperatorAccess] =
    useState(false);
  const [revokingOperatorAccess, setRevokingOperatorAccess] =
    useState(false);
  const [copiedOperatorAccess, setCopiedOperatorAccess] =
    useState<"link" | "code" | null>(null);
  const [displayAccess, setDisplayAccess] =
  useState<GenerateScoreDisplayAccessResponse | null>(null);
  const [revokingDisplayAccess, setRevokingDisplayAccess] =
    useState(false);
  const [copiedDisplayAccess, setCopiedDisplayAccess] =
    useState(false);
  const [currentInnings, setCurrentInnings] =
  useState<InningsResponse | null>(null);

  useEffect(() => {
    if (!Number.isInteger(numericMatchId) || numericMatchId <= 0) {
      setError("Invalid match ID.");
      setLoading(false);
      return;
    }
    if (permissionsLoading) {
      setLoading(true);
      return;
    }

    if (!canViewMatchPreparation) {
      setMatch(null);
      setError(
        "You do not have all required permissions to view match preparation.",
      );
      setLoading(false);
      return;
    }

  async function loadPreparation() {
    try {
      setLoading(true);
      setError("");

      const [matchResponse, playersResponse, lineupResponse] =
      await Promise.all([
        getMatchById(numericMatchId),
        getPlayers(),
        getMatchLineup(numericMatchId),
      ]);

    const inningsResponse = canViewLiveScoring
      ? await getMatchInnings(numericMatchId)
      : [];

      setMatch(matchResponse);
      setPlayers(playersResponse);
      setLineup(lineupResponse);

      const captainState: Record<number, number | ""> = {};
      const wicketKeeperState: Record<number, number | ""> = {};
      const finalizedState: Record<
        number,
        PlayingXIResponse | null
      > = {};

      await Promise.all(
        matchResponse.teams.map(async (team) => {
          const teamLineup = lineupResponse.filter(
            (item) => item.teamId === team.teamId,
          );

          const captain = teamLineup.find(
            (item) => item.captain && item.playing,
          );

          const wicketKeeper = teamLineup.find(
            (item) => item.wicketKeeper && item.playing,
          );

          captainState[team.teamId] = captain?.playerId ?? "";

          wicketKeeperState[team.teamId] =
            wicketKeeper?.playerId ?? "";

          try {
            const finalizedXI = await getFinalizedPlayingXI(
              numericMatchId,
              team.teamId,
            );

            finalizedState[team.teamId] = finalizedXI;
          } catch {
            // A 404 means this team's Playing XI has not been locked yet.
            finalizedState[team.teamId] = null;
          }
        }),
      );

      setCaptains(captainState);
      setWicketKeepers(wicketKeeperState);
      setFinalized(finalizedState);

      const liveInnings =
        inningsResponse.find(
          (item) => item.status === "IN_PROGRESS",
        ) ??
        inningsResponse.find(
          (item) => item.status === "LIVE",
        );

      setCurrentInnings(liveInnings ?? null);

      // Load toss result.
      // A 404 is expected when the toss has not been recorded yet.
      let tossResponse: TossResponse | null = null;

      try {
        tossResponse = await getToss(numericMatchId);
      } catch (err) {
        const message = err instanceof Error ? err.message : "";

        if (!message.includes("Toss not found")) {
          throw err;
        }
      }

      setToss(tossResponse);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to load match preparation.",
      );
    } finally {
      setLoading(false);
    }
  }

  void loadPreparation();
  }, [
    numericMatchId,
    permissionsLoading,
    canViewMatchPreparation,
    canViewLiveScoring,
  ]);

  const teams: TeamState[] = useMemo(
    () =>
      match?.teams.map((team) => ({
        teamId: team.teamId,
        teamName: team.teamName,
        shortName: team.shortName,
      })) ?? [],
    [match],
  );

  // Detect players selected in the Playing XI of more than one team.
  // Use distinct team IDs so duplicate legacy rows for the same team do not
  // incorrectly trigger the cross-team warning.
  const duplicateSquadPlayers: DuplicateSquadPlayer[] = useMemo(() => {
    const selectedPlayers = new Map<
      number,
      { playerName: string; teamIds: Set<number> }
    >();

    lineup
      .filter((item) => item.playing)
      .forEach((item) => {
        const existing = selectedPlayers.get(item.playerId);
        if (existing) {
          existing.teamIds.add(item.teamId);
        } else {
          selectedPlayers.set(item.playerId, {
            playerName: item.playerName,
            teamIds: new Set([item.teamId]),
          });
        }
      });

    return Array.from(selectedPlayers.entries())
      .filter(([, value]) => value.teamIds.size > 1)
      .map(([playerId, value]) => ({
        playerId,
        playerName: value.playerName,
        teamNames: Array.from(value.teamIds).map((teamId) => {
          const team = teams.find((candidate) => candidate.teamId === teamId);
          return team?.shortName || team?.teamName || `Team ${teamId}`;
        }),
      }));
  }, [lineup, teams]);

  const duplicateSquadPlayerIds = useMemo(
    () => new Set(duplicateSquadPlayers.map((player) => player.playerId)),
    [duplicateSquadPlayers],
  );

  const duplicateSquadMessage = duplicateSquadPlayers.length
    ? `Match cannot proceed. These players are selected in both team squads: ${duplicateSquadPlayers
        .map((player) => `${player.playerName} (${player.teamNames.join(" / ")})`)
        .join(", ")}. Remove each player from one team's squad and finalize again.`
    : "";

  function getTeamLineup(teamId: number) {
    return lineup.filter((item) => item.teamId === teamId);
  }

  function getTeamPlayers(teamId: number) {
    return players.filter(
      (player) =>
        player.active &&
        player.teams.some((team) => team.teamId === teamId),
    );
  }

  function isPlaying(teamId: number, playerId: number) {
    return getTeamLineup(teamId).some(
      (item) => item.playerId === playerId && item.playing,
    );
  }

  function collectScheduleWarnings(warnings?: string[]) {
    if (!warnings || warnings.length === 0) return;

    setScheduleWarnings((current) =>
      Array.from(new Set([...current, ...warnings]))
    );
  }

  async function savePlayer(
    teamId: number,
    playerId: number,
    playing: boolean,
  ) {
    if (finalized[teamId]) {
      return;
    }

    if (playing) {
      const selectedForAnotherTeam = lineup.find(
        (item) =>
          item.playerId === playerId &&
          item.teamId !== teamId &&
          item.playing,
      );

      if (selectedForAnotherTeam) {
        const otherTeam = teams.find(
          (team) => team.teamId === selectedForAnotherTeam.teamId,
        );
        setError(
          `${selectedForAnotherTeam.playerName} is already selected in ${otherTeam?.shortName || otherTeam?.teamName || "the other team's"} squad. Remove the player from that squad before selecting them here.`,
        );
        return;
      }
    }

    const currentCount = getTeamLineup(teamId).filter(
      (item) => item.playing,
    ).length;

    if (
      match?.format !== "CUSTOM" &&
      playing &&
      currentCount >= (match?.maxPlayersPerTeam ?? 11)
    ) {
      setError(
        `A Playing XI can contain only ${
          match?.maxPlayersPerTeam ?? 11
        } players.`
      );
      return;
    }

    try {
      setSavingPlayer(playerId);
      setError("");

      const response = await addPlayerToMatch(numericMatchId, {
        teamId,
        playerId,
        playing,
        captain: captains[teamId] === playerId,
        wicketKeeper: wicketKeepers[teamId] === playerId,
      });

      collectScheduleWarnings(response.warnings);

      setLineup((current) => {
        const existingIndex = current.findIndex(
          (item) =>
            item.teamId === teamId &&
            item.playerId === playerId,
        );

        if (existingIndex === -1) {
          return [...current, response];
        }

        const updated = [...current];
        updated[existingIndex] = response;
        return updated;
      });

      if (!playing) {
        if (captains[teamId] === playerId) {
          setCaptains((current) => ({
            ...current,
            [teamId]: "",
          }));
        }

        if (wicketKeepers[teamId] === playerId) {
          setWicketKeepers((current) => ({
            ...current,
            [teamId]: "",
          }));
        }
      }
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to update the Playing XI.",
      );
    } finally {
      setSavingPlayer(null);
    }
  }

  async function saveRole(
    teamId: number,
    playerId: number,
    role: "captain" | "wicketKeeper",
  ) {
    if (finalized[teamId]) {
      return;
    }

    if (!isPlaying(teamId, playerId)) {
      setError("Only a Playing XI player can be assigned this role.");
      return;
    }

    const teamLineup = getTeamLineup(teamId);

    const existingCaptain =
      role === "captain"
        ? captains[teamId]
        : teamLineup.find((item) => item.wicketKeeper)?.playerId ?? "";

    const existingWicketKeeper =
      role === "wicketKeeper"
        ? wicketKeepers[teamId]
        : teamLineup.find((item) => item.wicketKeeper)?.playerId ?? "";

    try {
      setSavingPlayer(playerId);
      setError("");

      const response = await addPlayerToMatch(numericMatchId, {
        teamId,
        playerId,
        playing: true,
        captain:
          role === "captain"
            ? playerId === Number(playerId)
            : existingCaptain === playerId,
        wicketKeeper:
          role === "wicketKeeper"
            ? playerId === Number(playerId)
            : existingWicketKeeper === playerId,
      });

      collectScheduleWarnings(response.warnings);

      setLineup((current) => {
        const updated = current.map((item) => {
          if (item.teamId !== teamId || !item.playing) {
            return item;
          }

          if (role === "captain") {
            return {
              ...item,
              captain: item.playerId === playerId,
            };
          }

          return {
            ...item,
            wicketKeeper: item.playerId === playerId,
          };
        });

        const index = updated.findIndex(
          (item) =>
            item.teamId === teamId &&
            item.playerId === playerId,
        );

        if (index === -1) {
          return [...updated, response];
        }

        updated[index] = response;
        return updated;
      });

      if (role === "captain") {
        setCaptains((current) => ({
          ...current,
          [teamId]: playerId,
        }));
      } else {
        setWicketKeepers((current) => ({
          ...current,
          [teamId]: playerId,
        }));
      }
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to update player role.",
      );
    } finally {
      setSavingPlayer(null);
    }
  }

  async function handleFinalize(teamId: number) {
    if (duplicateSquadPlayers.length > 0) {
      setError(duplicateSquadMessage);
      return;
    }

    const teamLineup = getTeamLineup(teamId).filter(
      (item) => item.playing,
    );

    const battingPlayerLimit = match?.maxPlayersPerTeam ?? 11;

    if (
      match?.format === "CUSTOM"
        ? teamLineup.length < battingPlayerLimit
        : teamLineup.length !== battingPlayerLimit
    ) {
      setError(
        match?.format === "CUSTOM"
          ? `At least ${battingPlayerLimit} players are required in the match squad.`
          : `Exactly ${battingPlayerLimit} players are required before finalizing.`
      );
      return;
    }

    const captainId = captains[teamId];

    if (!captainId) {
      setError("Please select a captain before finalizing.");
      return;
    }

    if (!teamLineup.some((item) => item.playerId === captainId)) {
      setError(
        `Captain must be one of the ${
          match?.maxPlayersPerTeam ?? 11
        } playing players.`
      );
      return;
    }

    const wicketKeeperId = wicketKeepers[teamId];

    if (!wicketKeeperId) {
      setError(
        `Wicket Keeper must be one of the ${
          match?.maxPlayersPerTeam ?? 11
        } playing players.`
      );
      return;
    }

    if (
      !teamLineup.some(
        (item) => item.playerId === wicketKeeperId,
      )
    ) {
      setError(
        "Wicket Keeper must be one of the 11 playing players.",
      );
      return;
    }

    try {
      setFinalizingTeam(teamId);
      setError("");

      const response = await finalizePlayingXI(
        numericMatchId,
        teamId,
      );

      collectScheduleWarnings(response.warnings);

      setFinalized((current) => ({
        ...current,
        [teamId]: response,
      }));
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to finalize the Playing XI.",
      );
    } finally {
      setFinalizingTeam(null);
    }
  }

  async function handleReplacePlayer(teamId: number) {
    const outPlayerId = replacementOut[teamId];
    const inPlayerId = replacementIn[teamId];

    if (!outPlayerId || !inPlayerId) {
      setError("Please select both the outgoing and incoming players.");
      return;
    }

    try {
      setReplacingTeam(teamId);
      setError("");

      const response = await replaceMatchPlayer(
        numericMatchId,
        teamId,
        {
          outPlayerId: Number(outPlayerId),
          inPlayerId: Number(inPlayerId),
        },
      );

      collectScheduleWarnings(response.warnings);

      setLineup((current) =>
        current.map((item) =>
          item.teamId === teamId &&
          item.playerId === Number(outPlayerId)
            ? response
            : item,
        ),
      );

      setCaptains((current) => ({
        ...current,
        [teamId]:
          current[teamId] === Number(outPlayerId)
            ? response.playerId
            : current[teamId],
      }));

      setWicketKeepers((current) => ({
        ...current,
        [teamId]:
          current[teamId] === Number(outPlayerId)
            ? response.playerId
            : current[teamId],
      }));

      setReplacementOut((current) => ({
        ...current,
        [teamId]: "",
      }));

      setReplacementIn((current) => ({
        ...current,
        [teamId]: "",
      }));
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to replace the player.",
      );
    } finally {
      setReplacingTeam(null);
    }
  }

  async function handleRecordToss() {
    if (duplicateSquadPlayers.length > 0) {
      setError(duplicateSquadMessage);
      return;
    }

    if (!tossWinnerId || !tossDecision) {
      setError("Please select the toss-winning team and decision.");
      return;
    }

    try {
      setRecordingToss(true);
      setError("");

      const response = await recordToss(numericMatchId, {
        winningTeamId: Number(tossWinnerId),
        decision: tossDecision,
      });

      setToss(response);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to record toss.",
      );
    } finally {
      setRecordingToss(false);
    }
  }

  async function handleGenerateOperatorAccess() {
    try {
      setGeneratingOperatorAccess(true);
      setError("");
      setCopiedOperatorAccess(null);
      setCopiedDisplayAccess(false);

      const response = await generateScoreOperatorAccess(numericMatchId);

      setOperatorAccess(response);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to generate score access.",
      );
    } finally {
      setGeneratingOperatorAccess(false);
    }
  }

  async function handleGenerateDisplayAccess() {
    try {
      setError("");
      setCopiedDisplayAccess(false);

      const response =
        await generateScoreDisplayAccess(numericMatchId);

      setDisplayAccess(response);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to generate public score display link.",
      );
    }
  }

  async function handleRevokeOperatorAccess() {
    try {
      setRevokingOperatorAccess(true);
      setError("");

      await revokeScoreOperatorAccess(numericMatchId);

      setOperatorAccess(null);
      setCopiedOperatorAccess(null);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to revoke score operator access.",
      );
    } finally {
      setRevokingOperatorAccess(false);
    }
  }

  async function handleRevokeDisplayAccess() {
    try {
      setRevokingDisplayAccess(true);
      setError("");

      await revokeScoreDisplayAccess(numericMatchId);

      setDisplayAccess(null);
      setCopiedDisplayAccess(false);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to revoke score display access.",
      );
    } finally {
      setRevokingDisplayAccess(false);
    }
  }

  async function handleStartFirstInnings() {
    if (!match || match.status !== "SCHEDULED") {
      setError("The first innings can only be started for a scheduled match.");
      return;
    }

    if (duplicateSquadPlayers.length > 0) {
      setError(duplicateSquadMessage);
      return;
    }

    if (!bothFinalized) {
      setError("Both teams must finalize their Playing XI first.");
      return;
    }

    if (!toss) {
      setError("Toss must be recorded before starting the innings.");
      return;
    }

    if (!match || teams.length !== 2) {
      setError("Match teams are not available.");
      return;
    }

    const tossWinnerId = toss.winningTeamId;

    const battingTeamId =
      toss.decision === "BAT"
        ? tossWinnerId
        : teams.find((team) => team.teamId !== tossWinnerId)?.teamId;

    const bowlingTeamId =
      toss.decision === "BOWL"
        ? tossWinnerId
        : teams.find((team) => team.teamId !== tossWinnerId)?.teamId;

    if (!battingTeamId || !bowlingTeamId) {
      setError("Unable to determine batting and bowling teams from the toss.");
      return;
    }

    try {
      setStartingInnings(true);
      setError("");

      await startMatchInnings(numericMatchId, {
        inningsNumber: 1,
        battingTeamId,
        bowlingTeamId,
      });

      window.location.href = `/score/match/${numericMatchId}`;
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to start the first innings.",
      );
    } finally {
      setStartingInnings(false);
    }
  }

  if (loading) {
    return (
      <>
        <PageMeta
          title="Match Preparation | CricketLocal"
          description="Prepare and finalize the Playing XI."
        />
        <PageBreadcrumb pageTitle="Match Preparation" />

        <div className="rounded-2xl border border-gray-200 bg-white p-8 text-center text-sm text-gray-500 dark:border-gray-800 dark:bg-white/[0.03] dark:text-gray-400">
          Loading match preparation...
        </div>
      </>
    );
  }

  if (!match) {
    return (
      <>
        <PageMeta
          title="Match Preparation | CricketLocal"
          description="Prepare and finalize the Playing XI."
        />
        <PageBreadcrumb pageTitle="Match Preparation" />

        <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
          {error || "Match not found."}
        </div>
      </>
    );
  }

  const bothFinalized =
    teams.length === 2 &&
    teams.every((team) => Boolean(finalized[team.teamId]));

  return (
    <>
      <PageMeta
        title={`${match.name} | Match Preparation`}
        description="Prepare and finalize the Playing XI."
      />

      <PageBreadcrumb pageTitle="Match Preparation" />

      <div className="space-y-6">
        {/* Match summary */}
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03] sm:p-6">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <p className="text-xs font-medium uppercase tracking-wide text-brand-500">
                {match.seriesName ?? "Standalone Match"}
              </p>

              <h3 className="mt-1 text-xl font-semibold text-gray-800 dark:text-white/90">
                {match.name}
              </h3>

              <div className="mt-2">
                <Badge
                  size="sm"
                  color={
                    match.status === "LIVE"
                      ? "success"
                      : match.status === "COMPLETED"
                        ? "info"
                        : match.status === "ABANDONED" || match.status === "CANCELLED"
                          ? "error"
                          : "warning"
                  }
                >
                  {match.status}
                </Badge>
              </div>

              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                {match.teams[0]?.shortName ?? match.teams[0]?.teamName}{" "}
                vs{" "}
                {match.teams[1]?.shortName ?? match.teams[1]?.teamName}
                {" · "}
                {match.format}
                {" · "}
                {match.totalOvers} overs
              </p>

              {match.venue && (
                <p className="mt-1 text-xs text-gray-400 dark:text-gray-500">
                  {match.venue}
                </p>
              )}
            </div>

            <Link
              to="/matches"
              className="inline-flex h-10 items-center justify-center rounded-lg border border-gray-300 px-4 text-sm font-medium text-gray-700 transition hover:bg-gray-50 dark:border-gray-700 dark:text-gray-300 dark:hover:bg-white/[0.03]"
            >
              Back to Matches
            </Link>
          </div>
        </div>

        {/* Standalone completed matches expose MOM selection on this page. */}
        {match.seriesId == null && match.status === "COMPLETED" && (
          <PlayerAwardManager
            scope="match"
            recordId={match.id}
            completed
            canEdit={hasPermission("MATCHES", "EDIT")}
            award={match.manOfTheMatch ?? null}
          />
        )}

        {duplicateSquadPlayers.length > 0 && (
          <div
            role="alert"
            aria-live="assertive"
            className="rounded-xl border border-error-300 bg-error-50 p-4 text-sm text-error-700 dark:border-error-500/30 dark:bg-error-500/10 dark:text-error-300"
          >
            <h4 className="font-semibold">
              Duplicate players detected in both team squads
            </h4>
            <p className="mt-1">
              The match cannot proceed until each duplicate player is removed
              from one team's squad.
            </p>
            <ul className="mt-2 list-disc space-y-1 pl-5">
              {duplicateSquadPlayers.map((player) => (
                <li key={player.playerId}>
                  <span className="font-semibold">{player.playerName}</span>
                  {" — "}
                  {player.teamNames.join(" and ")}
                </li>
              ))}
            </ul>
          </div>
        )}

        {error && (
          <div className="rounded-xl border border-error-200 bg-error-50 p-4 text-sm text-error-600 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-400">
            {error}
          </div>
        )}
        {scheduleWarnings.length > 0 && (
        <div
          role="alert"
          aria-live="polite"
          className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-800 dark:border-amber-500/30 dark:bg-amber-500/10 dark:text-amber-300"
        >
          <div className="flex items-center justify-between gap-3">
            <h4 className="font-semibold">
              Match Scheduling Conflict
            </h4>

            <button
              type="button"
              onClick={() => setScheduleWarnings([])}
              className="text-xs font-medium underline"
            >
              Dismiss
            </button>
          </div>

          <ul className="mt-2 list-disc space-y-1 pl-5">
            {scheduleWarnings.map((warning, index) => (
              <li key={`${index}-${warning}`}>
                {warning}
              </li>
            ))}
          </ul>

          <p className="mt-2 text-xs">
            You can continue with player selection and Playing XI finalization.
          </p>
        </div>
      )}

        {/* Readiness */}
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {teams.map((team) => {
            const count = getTeamLineup(team.teamId).filter(
              (item) => item.playing,
            ).length;

            const isFinalized = Boolean(finalized[team.teamId]);

            return (
              <div
                key={team.teamId}
                className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]"
              >
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-sm font-semibold text-gray-800 dark:text-white/90">
                      {team.shortName}
                    </p>

                    <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                      {team.teamName}
                    </p>
                  </div>

                  <Badge
                    size="sm"
                    color={isFinalized ? "success" : "warning"}
                  >
                    {isFinalized
                    ? "XI Finalized"
                    : `${count} / ${match?.maxPlayersPerTeam ?? 11}`}
                  </Badge>
                </div>
              </div>
            );
          })}
        </div>

        {/* Playing XI */}
        <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
          {teams.map((team) => {
            const teamLineup = getTeamLineup(team.teamId);
            const playingCount = teamLineup.filter(
              (item) => item.playing,
            ).length;

            const isFinalized = Boolean(finalized[team.teamId]);

            return (
              <div
                key={team.teamId}
                className="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]"
              >
                <div className="border-b border-gray-100 px-5 py-5 dark:border-gray-800">
                  <div className="flex items-center justify-between">
                    <div>
                      <h4 className="font-semibold text-gray-800 dark:text-white/90">
                        {team.shortName}
                      </h4>

                      <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                        {match.format === "CUSTOM"
                          ? "Select Match Squad"
                          : "Select Playing Players"}
                      </p>
                    </div>

                    <Badge
                      size="sm"
                      color={
                        isFinalized
                          ? "success"
                          : playingCount === (match?.maxPlayersPerTeam ?? 11)
                            ? "info"
                            : "warning"
                      }
                    >
                      {isFinalized
                        ? "Finalized"
                        : match.format === "CUSTOM"
                          ? `${playingCount} selected · ${match.maxPlayersPerTeam} batting places`
                          : `${playingCount} / ${match.maxPlayersPerTeam ?? 11}`}
                    </Badge>
                  </div>
                </div>

                <div className="p-5">
                  <div className="max-h-[420px] space-y-2 overflow-y-auto pr-1">
                    {getTeamPlayers(team.teamId).map((player) => {
                      const playing = isPlaying(
                        team.teamId,
                        player.id,
                      );

                      return (
                        <label
                          key={player.id}
                          className={`flex items-center justify-between rounded-lg border px-3 py-2.5 ${
                            playing
                              ? "border-brand-300 bg-brand-50 dark:border-brand-500/30 dark:bg-brand-500/10"
                              : "border-gray-200 dark:border-gray-800"
                          } ${
                            isFinalized
                              ? "cursor-default opacity-75"
                              : "cursor-pointer"
                          }`}
                        >
                          <div className="flex items-center gap-3">
                            <input
                              type="checkbox"
                              checked={playing}
                              disabled={
                                !canEditMatchPreparation ||
                                isFinalized ||
                                savingPlayer === player.id
                              }
                              onChange={() =>
                                void savePlayer(
                                  team.teamId,
                                  player.id,
                                  !playing,
                                )
                              }
                              className="h-4 w-4 rounded border-gray-300 text-brand-500 focus:ring-brand-500"
                            />

                            <div>
                              <div className="flex flex-wrap items-center gap-2">
                                <p className="text-sm font-medium text-gray-800 dark:text-white/90">
                                  {player.displayName}
                                </p>
                                {duplicateSquadPlayerIds.has(player.id) && (
                                  <Badge size="sm" color="error">
                                    Duplicate
                                  </Badge>
                                )}
                              </div>

                              <p className="text-xs text-gray-500 dark:text-gray-400">
                                {player.role}
                              </p>
                            </div>
                          </div>

                          <div className="flex gap-1">
                            {teamLineup.some(
                              (item) =>
                                item.playerId === player.id &&
                                item.captain,
                            ) && (
                              <Badge size="sm" color="info">
                                C
                              </Badge>
                            )}

                            {teamLineup.some(
                              (item) =>
                                item.playerId === player.id &&
                                item.wicketKeeper,
                            ) && (
                              <Badge size="sm" color="success">
                                WK
                              </Badge>
                            )}
                          </div>
                        </label>
                      );
                    })}
                  </div>

                  <div className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                        Captain
                      </label>

                      <select
                        value={captains[team.teamId] ?? ""}
                        disabled={!canEditMatchPreparation || isFinalized}
                        onChange={(event) => {
                          const playerId = Number(event.target.value);

                          if (!playerId) {
                            return;
                          }

                          void saveRole(
                            team.teamId,
                            playerId,
                            "captain",
                          );
                        }}
                        className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                      >
                        <option value="">Select captain</option>

                        {teamLineup
                          .filter((item) => item.playing)
                          .map((item) => (
                            <option
                              key={item.playerId}
                              value={item.playerId}
                            >
                              {item.playerName}
                            </option>
                          ))}
                      </select>
                    </div>

                    <div>
                      <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                        Wicket Keeper
                      </label>

                      <select
                        value={wicketKeepers[team.teamId] ?? ""}
                        disabled={!canEditMatchPreparation || isFinalized}
                        onChange={(event) => {
                          const playerId = Number(event.target.value);

                          if (!playerId) {
                            return;
                          }

                          void saveRole(
                            team.teamId,
                            playerId,
                            "wicketKeeper",
                          );
                        }}
                        className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                      >
                        <option value="">
                          Select wicket keeper
                        </option>

                        {teamLineup
                          .filter((item) => item.playing)
                          .map((item) => (
                            <option
                              key={item.playerId}
                              value={item.playerId}
                            >
                              {item.playerName}
                            </option>
                          ))}
                      </select>
                    </div>
                  </div>

                  <button
                    type="button"
                    disabled={
                       !canEditMatchPreparation ||
                       isFinalized ||
                       duplicateSquadPlayers.length > 0 ||
                       finalizingTeam === team.teamId ||
                       (match?.format === "CUSTOM"
                        ? playingCount < (match?.maxPlayersPerTeam ?? 11)
                        : playingCount !== (match?.maxPlayersPerTeam ?? 11)) ||
                      !captains[team.teamId] ||
                      !wicketKeepers[team.teamId]
                    }
                    onClick={() => void handleFinalize(team.teamId)}
                    className="mt-5 inline-flex h-11 w-full items-center justify-center rounded-lg bg-brand-500 px-4 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    {isFinalized
                      ? "Squad Finalized"
                      : match?.format === "CUSTOM"
                        ? `${playingCount} selected · ${match.maxPlayersPerTeam} batting places`
                        : `${playingCount} / ${match?.maxPlayersPerTeam ?? 11}`}
                  </button>
                      {isFinalized && match.format !== "CUSTOM" && (
                      <div className="mt-5 rounded-xl border border-gray-200 bg-gray-50 p-4 dark:border-gray-800 dark:bg-white/[0.03]">
                        <div className="mb-3">
                          <h5 className="text-sm font-semibold text-gray-800 dark:text-white/90">
                            Replace Player
                          </h5>
                          <p className="mt-1 text-xs text-gray-500 dark:text-gray-400">
                            Replace a finalized player with another active player
                            from this team&apos;s squad.
                          </p>
                        </div>

                        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                          <select
                            value={replacementOut[team.teamId] ?? ""}
                            onChange={(event) =>
                              setReplacementOut((current) => ({
                                ...current,
                                [team.teamId]: event.target.value
                                  ? Number(event.target.value)
                                  : "",
                              }))
                            }
                            className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                          >
                            <option value="">Select player to replace</option>

                            {teamLineup
                              .filter((item) => item.playing)
                              .map((item) => (
                                <option
                                  key={item.playerId}
                                  value={item.playerId}
                                >
                                  {item.playerName}
                                </option>
                              ))}
                          </select>

                          <select
                            value={replacementIn[team.teamId] ?? ""}
                            onChange={(event) =>
                              setReplacementIn((current) => ({
                                ...current,
                                [team.teamId]: event.target.value
                                  ? Number(event.target.value)
                                  : "",
                              }))
                            }
                            className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                          >
                            <option value="">Select replacement player</option>

                            {getTeamPlayers(team.teamId)
                              .filter(
                                (player) =>
                                  !isPlaying(team.teamId, player.id),
                              )
                              .map((player) => (
                                <option key={player.id} value={player.id}>
                                  {player.displayName}
                                </option>
                              ))}
                          </select>
                        </div>

                        <button
                          type="button"
                          disabled={
                            !canEditMatchPreparation ||
                            replacingTeam === team.teamId ||
                            !replacementOut[team.teamId] ||
                            !replacementIn[team.teamId]
                          }
                          onClick={() =>
                            void handleReplacePlayer(team.teamId)
                          }
                          className="mt-3 inline-flex h-10 w-full items-center justify-center rounded-lg border border-brand-500 px-4 text-sm font-medium text-brand-500 transition hover:bg-brand-50 disabled:cursor-not-allowed disabled:opacity-50 dark:hover:bg-brand-500/10"
                        >
                          {replacingTeam === team.teamId
                            ? "Replacing..."
                            : "Replace Player"}
                        </button>

                        <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
                          A player who has already batted or bowled cannot be
                          replaced.
                        </p>
                      </div>
                    )}
                </div>
              </div>
            );
          })}
        </div>

        {/* Workflow gates */}
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
          <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
            <div className="flex items-start justify-between gap-4">
              <div>
                <h4 className="font-semibold text-gray-800 dark:text-white/90">
                  Support Verification
                </h4>

                <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                  CricketLocal support must verify both Playing XIs
                  before the toss.
                </p>
              </div>

              <Badge size="sm" color="warning">
                {bothFinalized ? "Pending" : "Locked"}
              </Badge>
            </div>

            <div className="mt-4 rounded-lg bg-gray-50 p-3 text-xs text-gray-500 dark:bg-white/[0.03] dark:text-gray-400">
              {bothFinalized
                ? "Both teams have finalized their XI. Support verification is the next step."
                : "Locked until both teams finalize their Playing XI."}
            </div>
          </div>

          <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
            <div className="flex items-start justify-between gap-4">
              <div>
                <h4 className="font-semibold text-gray-800 dark:text-white/90">
                  Toss
                </h4>

                <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                  Record the toss result before starting the match.
                </p>
              </div>

              <Badge size="sm" color={toss ? "success" : "warning"}>
                {toss ? "Recorded" : "Pending"}
              </Badge>
            </div>

            {toss ? (
              <div className="mt-4 rounded-lg bg-gray-50 p-4 dark:bg-white/[0.03]">
                <p className="text-sm text-gray-500 dark:text-gray-400">
                  Toss won by
                </p>

                <p className="mt-1 font-semibold text-gray-800 dark:text-white/90">
                  {toss.winningTeamName}
                </p>

                <p className="mt-3 text-sm text-gray-500 dark:text-gray-400">
                  Decision
                </p>

                <p className="mt-1 font-semibold text-gray-800 dark:text-white/90">
                  {toss.decision === "BAT" ? "Bat First" : "Bowl First"}
                </p>
              </div>
            ) : (
              <>
                <div className="mt-4 space-y-4">
                  <div>
                    <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                      Toss Winner
                    </label>

                    <select
                      value={tossWinnerId}
                      onChange={(event) =>
                        setTossWinnerId(
                          event.target.value
                            ? Number(event.target.value)
                            : "",
                        )
                      }
                      disabled={
                        !canEditMatchPreparation ||
                        !bothFinalized ||
                        recordingToss
                      }
                      className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                    >
                      <option value="">Select toss winner</option>

                      {teams.map((team) => (
                        <option key={team.teamId} value={team.teamId}>
                          {team.shortName}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                      Decision
                    </label>

                    <select
                      value={tossDecision}
                      onChange={(event) =>
                        setTossDecision(
                          event.target.value as TossDecision | "",
                        )
                      }
                      disabled={!bothFinalized || recordingToss}
                      className="h-11 w-full rounded-lg border border-gray-300 bg-transparent px-3 text-sm text-gray-800 outline-none focus:border-brand-300 focus:ring-3 focus:ring-brand-500/10 dark:border-gray-700 dark:bg-gray-900 dark:text-white/90"
                    >
                      <option value="">Select decision</option>
                      <option value="BAT">Bat First</option>
                      <option value="BOWL">Bowl First</option>
                    </select>
                  </div>
                </div>

                <button
                  type="button"
                  disabled={
                     !bothFinalized ||
                     duplicateSquadPlayers.length > 0 ||
                     !tossWinnerId ||
                    !tossDecision ||
                    recordingToss
                  }
                  onClick={() => void handleRecordToss()}
                  className="mt-5 inline-flex h-11 w-full items-center justify-center rounded-lg bg-brand-500 px-4 text-sm font-medium text-white transition hover:bg-brand-600 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {recordingToss
                    ? "Recording Toss..."
                    : "Record Toss"}
                </button>

                {!bothFinalized && (
                  <div className="mt-4 rounded-lg bg-gray-50 p-3 text-xs text-gray-500 dark:bg-white/[0.03] dark:text-gray-400">
                    Toss is locked until both teams finalize their Playing XI.
                  </div>
                )}

                {duplicateSquadPlayers.length > 0 && (
                  <div className="mt-4 rounded-lg border border-error-200 bg-error-50 p-3 text-xs text-error-700 dark:border-error-500/20 dark:bg-error-500/10 dark:text-error-300">
                    Toss is blocked until the duplicate players are removed
                    from one team's squad.
                  </div>
                )}
              </>
            )}
          </div>
        </div>
        {match.status === "LIVE" && (
          <div className="rounded-2xl border border-green-200 bg-green-50 p-5 dark:border-green-900/40 dark:bg-green-950/20">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <h4 className="font-semibold text-gray-800 dark:text-white/90">
                  Match Live
                </h4>

                <p className="mt-1 text-sm text-gray-600 dark:text-gray-400">
                  {currentInnings
                    ? `Innings ${currentInnings.inningsNumber} is currently in progress.`
                    : "The match has started. Open live scoring to view or continue the innings."}
                </p>

                {currentInnings && (
                  <p className="mt-2 text-sm font-medium text-gray-700 dark:text-gray-300">
                    {currentInnings.battingTeamShortName} are batting.
                  </p>
                )}
              </div>

              {canViewLiveScoring && (
                <Link
                  to={`/score/match/${numericMatchId}`}
                  className="inline-flex h-11 items-center justify-center rounded-lg bg-success-600 px-5 text-sm font-semibold text-white shadow-sm transition hover:bg-success-700"
                >
                  Open Live Score
                </Link>
              )}
            </div>
          </div>
        )}

        {match.status === "COMPLETED" && (
          <div className="rounded-2xl border border-blue-200 bg-blue-50 p-5 dark:border-blue-900/40 dark:bg-blue-950/20">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <h4 className="font-semibold text-gray-800 dark:text-white/90">
                  Match Completed
                </h4>
                <p className="mt-1 text-sm text-gray-600 dark:text-gray-400">
                  This match has been completed. The first innings cannot be started again.
                </p>
              </div>
              {hasPermission("SCORECARDS", "VIEW") && (
                <Link
                  to={`/scorecards/${numericMatchId}`}
                  className="inline-flex h-11 items-center justify-center rounded-lg bg-brand-500 px-5 text-sm font-semibold text-white shadow-sm transition hover:bg-brand-600"
                >
                  View Scorecard
                </Link>
              )}
            </div>
          </div>
        )}

        {(match.status === "ABANDONED" || match.status === "CANCELLED") && (
          <div className="rounded-2xl border border-red-200 bg-red-50 p-5 dark:border-red-900/40 dark:bg-red-950/20">
            <h4 className="font-semibold text-red-800 dark:text-red-300">
              Match {match.status === "ABANDONED" ? "Abandoned" : "Cancelled"}
            </h4>
            <p className="mt-1 text-sm text-red-700 dark:text-red-400">
              This match cannot be started.
            </p>
          </div>
        )}

        {match.status === "SCHEDULED" && toss && bothFinalized && !currentInnings && duplicateSquadPlayers.length === 0 && (
          <div className="rounded-2xl border border-green-200 bg-green-50 p-5 dark:border-green-900/40 dark:bg-green-950/20">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <h4 className="font-semibold text-gray-800 dark:text-white/90">
                  Match Ready
                </h4>

                <p className="mt-1 text-sm text-gray-600 dark:text-gray-400">
                  {toss.decision === "BAT"
                    ? `${toss.winningTeamShortName} won the toss and will bat first.`
                    : `${toss.winningTeamShortName} won the toss and will bowl first.`}
                </p>

                <p className="mt-2 text-sm font-medium text-gray-700 dark:text-gray-300">
                  Ready to start the first innings.
                </p>
              </div>

              <button
                type="button"
                onClick={() => void handleStartFirstInnings()}
                disabled={
                  !canCreateInnings ||
                  startingInnings ||
                  duplicateSquadPlayers.length > 0
                }
                className="inline-flex h-11 items-center justify-center rounded-lg bg-success-600 px-5 text-sm font-semibold text-white shadow-sm transition hover:bg-success-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {startingInnings
                  ? "Starting Innings..."
                  : "Start First Innings"}
              </button>
            </div>
          </div>
        )}
        {/* Score Operator Access */}
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <h4 className="font-semibold text-gray-800 dark:text-white/90">
                Score Operator Access
              </h4>

              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Generate a private link and security code for the person operating
                the live score.
              </p>
            </div>

            <Badge
              size="sm"
              color={operatorAccess ? "success" : "warning"}
            >
              {operatorAccess ? "Active" : "Not Generated"}
            </Badge>
          </div>

          {!operatorAccess ? (
            <div className="mt-5">
              {canEditOperatorAccess && (
                <Button
                  onClick={() => void handleGenerateOperatorAccess()}
                  disabled={generatingOperatorAccess}
                >
                  {generatingOperatorAccess
                    ? "Generating..."
                    : "Generate Operator Access"}
                </Button>
              )}
            </div>
          ) : (
            <div className="mt-5 space-y-4">
              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Operator Link
                </label>

                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    type="text"
                    readOnly
                    value={`${window.location.origin}/score/operator/${operatorAccess.accessToken}`}
                    className="h-11 min-w-0 flex-1 rounded-lg border border-gray-300 bg-gray-50 px-3 text-sm text-gray-700 outline-none dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300"
                  />

                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      void navigator.clipboard.writeText(
                        `${window.location.origin}/score/operator/${operatorAccess.accessToken}`,
                      );
                      setCopiedOperatorAccess("link");
                      window.setTimeout(
                        () => setCopiedOperatorAccess(null),
                        2000,
                      );
                    }}
                  >
                    {copiedOperatorAccess === "link"
                      ? "Copied"
                      : "Copy Link"}
                  </Button>
                </div>
              </div>

              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Security Code
                </label>

                <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
                  <div className="rounded-lg border border-gray-300 bg-gray-50 px-4 py-2.5 font-mono text-lg font-semibold tracking-[0.3em] text-gray-800 dark:border-gray-700 dark:bg-gray-900 dark:text-white">
                    {operatorAccess.securityCode}
                  </div>

                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      void navigator.clipboard.writeText(
                        operatorAccess.securityCode,
                      );
                      setCopiedOperatorAccess("code");
                      window.setTimeout(
                        () => setCopiedOperatorAccess(null),
                        2000,
                      );
                    }}
                  >
                    {copiedOperatorAccess === "code"
                      ? "Copied"
                      : "Copy Code"}
                  </Button>
                </div>
              </div>

              <p className="text-xs text-gray-500 dark:text-gray-400">
                Expires:{" "}
                {new Date(operatorAccess.expiresAt).toLocaleString()}
              </p>

              <div className="flex justify-end">
                {canDeleteOperatorAccess && (
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => void handleRevokeOperatorAccess()}
                    disabled={revokingOperatorAccess}
                    className="text-error-600 ring-error-300 hover:bg-error-50"
                  >
                    {revokingOperatorAccess ? "Revoking..." : "Revoke Access"}
                  </Button>
                )}
              </div>
            </div>
          )}
        </div>
        {/* Public Score Display Access */}
        <div className="rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-white/[0.03]">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <h4 className="font-semibold text-gray-800 dark:text-white/90">
                Public Score Display
              </h4>

              <p className="mt-1 text-sm text-gray-500 dark:text-gray-400">
                Generate a public link that anyone can use to view the live score.
              </p>
            </div>

            <Badge
              size="sm"
              color={displayAccess ? "success" : "warning"}
            >
              {displayAccess ? "Active" : "Not Generated"}
            </Badge>
          </div>

          {!displayAccess ? (
            <div className="mt-5">
              {canEditDisplayAccess && (
                <Button
                  size="sm"
                  onClick={() => void handleGenerateDisplayAccess()}
                >
                  Generate Public Display Link
                </Button>
              )}
              <p className="mt-2 text-xs text-gray-500 dark:text-gray-400">
                Generate this link once and share it with viewers on any number of devices.
              </p>
            </div>
          ) : (
            <div className="mt-5 space-y-4">
              <div>
                <label className="mb-1.5 block text-sm font-medium text-gray-700 dark:text-gray-300">
                  Public Display Link
                </label>

                <div className="flex flex-col gap-2 sm:flex-row">
                  <input
                    type="text"
                    readOnly
                    value={`${window.location.origin}/score/display/${displayAccess.displayToken}`}
                    className="h-11 min-w-0 flex-1 rounded-lg border border-gray-300 bg-gray-50 px-3 text-sm text-gray-700 outline-none dark:border-gray-700 dark:bg-gray-900 dark:text-gray-300"
                  />

                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      void navigator.clipboard.writeText(
                        `${window.location.origin}/score/display/${displayAccess.displayToken}`,
                      );

                      setCopiedDisplayAccess(true);

                      window.setTimeout(
                        () => setCopiedDisplayAccess(false),
                        2000,
                      );
                    }}
                  >
                    {copiedDisplayAccess ? "Copied" : "Copy Link"}
                  </Button>
                </div>
              </div>

              <p className="text-xs text-gray-500 dark:text-gray-400">
                This public link remains active until it is explicitly revoked.
              </p>

              <div className="flex justify-end">
                {canDeleteDisplayAccess && (
                  <Button
                  size="sm"
                  variant="outline"
                  onClick={() => void handleRevokeDisplayAccess()}
                  disabled={revokingDisplayAccess}
                  className="text-error-600 ring-error-300 hover:bg-error-50"
                >
                  {revokingDisplayAccess
                    ? "Revoking..."
                    : "Revoke Access"}
                </Button>
               )}
              </div>
            </div>
          )}
        </div>
      </div>
    </>
  );
}
