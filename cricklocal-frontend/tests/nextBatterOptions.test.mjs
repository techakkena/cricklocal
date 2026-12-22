import test from "node:test";
import assert from "node:assert/strict";
import { getNextBatterOptions } from "../src/utils/nextBatterOptions.ts";

test("excludes players who appeared in surviving deliveries", () => {
  const lineup = Array.from({ length: 10 }, (_, index) => ({
    playerId: index + 1,
    teamId: 100,
    playing: true,
  }));

  const deliveries = [
    {
      batterId: 1,
      nonStrikerId: 2,
      dismissedPlayerId: 2,
    },
    {
      batterId: 3,
      nonStrikerId: 1,
      dismissedPlayerId: null,
    },
  ];

  const options = getNextBatterOptions(
    lineup,
    100,
    deliveries,
    4,
    5,
  );

  assert.deepEqual(
    options.map((player) => player.playerId),
    [6, 7, 8, 9, 10],
  );
});

test("excludes non-playing players, other-team players and current batters", () => {
  const lineup = [
    { playerId: 1, teamId: 100, playing: true },
    { playerId: 2, teamId: 100, playing: false },
    { playerId: 3, teamId: 200, playing: true },
    { playerId: 4, teamId: 100, playing: true },
    { playerId: 5, teamId: 100, playing: true },
    { playerId: 6, teamId: 100, playing: true },
  ];

  const options = getNextBatterOptions(
    lineup,
    100,
    [],
    4,
    5,
  );

  assert.deepEqual(
    options.map((player) => player.playerId),
    [1, 6],
  );
});


test("allows an active retired-hurt batter to return without opening another batting place", () => {
  const lineup = Array.from({ length: 5 }, (_, index) => ({
    playerId: index + 1,
    teamId: 100,
    playing: true,
  }));

  const deliveries = [
    { batterId: 1, nonStrikerId: 2, dismissedPlayerId: null },
    { batterId: 3, nonStrikerId: 1, dismissedPlayerId: null },
  ];

  const options = getNextBatterOptions(
    lineup,
    100,
    deliveries,
    3,
    1,
    3,
    [2],
    [1, 2, 3],
  );

  assert.deepEqual(
    options.map((player) => player.playerId),
    [2],
  );
});

test("makes a zero-stat incoming batter available after undoing the wicket", () => {
  const lineup = Array.from({ length: 6 }, (_, index) => ({
    playerId: index + 1,
    teamId: 100,
    playing: true,
  }));

  // The wicket delivery has been removed. The incoming batter (player 4)
  // still has an empty scorecard row, so the UI passes that ID in the
  // legacy knownParticipantIds argument. It must not block player 4.
  const survivingDeliveries = [
    { batterId: 1, nonStrikerId: 2, dismissedPlayerId: null },
    { batterId: 3, nonStrikerId: 1, dismissedPlayerId: null },
  ];

  const options = getNextBatterOptions(
    lineup,
    100,
    survivingDeliveries,
    3,
    1,
    6,
    [],
    [1, 2, 3, 4],
  );

  assert.deepEqual(
    options.map((player) => player.playerId),
    [4, 5, 6],
  );
});
