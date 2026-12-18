
export interface BatterLineupOption {
  playerId: number;
  teamId: number;
  playing: boolean;
}

export interface BatterDeliveryParticipation {
  batterId: number;
  nonStrikerId: number;
  dismissedPlayerId: number | null;
  wicketType?: string | null;
}

export function getNextBatterOptions<
  T extends {
    playerId: number;
    teamId: number;
    playing: boolean;
  },
>(
  lineup: T[],
  battingTeamId: number | undefined,
  deliveries: BatterDeliveryParticipation[],
  strikerId: number | null | undefined,
  nonStrikerId: number | null | undefined,
  battingParticipantLimit?: number,
  retiredHurtPlayerIdsFromScorecard: number[] = [],
  knownParticipantIds: number[] = [],
): T[] {
  const appearedPlayerIds = new Set<number>();
  const retiredHurtPlayerIds = new Set<number>();
  const dismissedPlayerIds = new Set<number>();

  for (const delivery of deliveries) {
    appearedPlayerIds.add(delivery.batterId);
    appearedPlayerIds.add(delivery.nonStrikerId);

    const playerId = delivery.dismissedPlayerId;
    const isRetiredHurtEvent = delivery.wicketType === "RETIRED_HURT";

    // A player who appears in a later ball has returned from retirement.
    // Do not clear the status on the legacy retirement event itself.
    if (!isRetiredHurtEvent) {
      retiredHurtPlayerIds.delete(delivery.batterId);
      retiredHurtPlayerIds.delete(delivery.nonStrikerId);
    }

    if (playerId == null) continue;

    if (isRetiredHurtEvent) {
      retiredHurtPlayerIds.add(playerId);
    } else if (delivery.wicketType != null) {
      dismissedPlayerIds.add(playerId);
      retiredHurtPlayerIds.delete(playerId);
    }
  }

  retiredHurtPlayerIdsFromScorecard.forEach((playerId) => {
    retiredHurtPlayerIds.add(playerId);
  });

  knownParticipantIds.forEach((playerId) => {
    appearedPlayerIds.add(playerId);
  });

  const currentlyAppearedPlayerIds = new Set(appearedPlayerIds);

  if (strikerId != null) {
    currentlyAppearedPlayerIds.add(strikerId);
  }

  if (nonStrikerId != null) {
    currentlyAppearedPlayerIds.add(nonStrikerId);
  }

  return lineup.filter((player) => {
    const isEligibleTeamPlayer =
      player.teamId === battingTeamId && player.playing;

    const isCurrentlyAtCrease =
      player.playerId === strikerId ||
      player.playerId === nonStrikerId;

    const canReturnAfterRetiredHurt =
      retiredHurtPlayerIds.has(player.playerId) &&
      !dismissedPlayerIds.has(player.playerId);

    const isNewParticipant =
        !currentlyAppearedPlayerIds.has(player.playerId);

    const participantLimitReached =
      battingParticipantLimit != null &&
      currentlyAppearedPlayerIds.size >= battingParticipantLimit;

    if (
      isNewParticipant &&
      participantLimitReached
    ) {
      return false;
    }
    return (
      isEligibleTeamPlayer &&
      !isCurrentlyAtCrease &&
      (
        !appearedPlayerIds.has(player.playerId) ||
        canReturnAfterRetiredHurt
      )
    );
  });
}
