package com.cricklocal.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SeriesPlayerDraftTurnCalculatorTest {

    @Test
    void alternatesFromConfiguredFirstPickTeam() {
        assertEquals(10L, SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                10L, 20L, 10L, 0, 1, 1, 15));
        assertEquals(20L, SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                10L, 20L, 10L, 1, 2, 1, 15));
        assertEquals(10L, SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                10L, 20L, 10L, 2, 2, 2, 15));
    }

    @Test
    void skipsSquadThatHasAlreadyReachedItsTarget() {
        assertEquals(20L, SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                10L, 20L, 10L, 4, 15, 4, 15));
        assertNull(SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                10L, 20L, 10L, 4, 15, 15, 15));
    }
}
