package com.cricklocal.service;

/**
 * Calculates the next captain turn. If one squad is already full, its turn is
 * skipped so the other captain can complete the remaining squad.
 */
public final class SeriesPlayerDraftTurnCalculator {

    private SeriesPlayerDraftTurnCalculator() {
    }

    public static Long nextPickTeamId(
            Long teamAId,
            Long teamBId,
            Long firstPickTeamId,
            int picksMade,
            long teamACount,
            long teamBCount,
            int playersPerTeam) {

        if (teamACount >= playersPerTeam && teamBCount >= playersPerTeam) {
            return null;
        }

        Long alternate = picksMade % 2 == 0
                ? firstPickTeamId
                : (firstPickTeamId.equals(teamAId) ? teamBId : teamAId);

        long preferredCount = alternate.equals(teamAId) ? teamACount : teamBCount;
        if (preferredCount < playersPerTeam) {
            return alternate;
        }

        return alternate.equals(teamAId) ? teamBId : teamAId;
    }
}
