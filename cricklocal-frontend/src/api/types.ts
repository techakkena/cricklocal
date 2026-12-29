export type MatchStatus =
  | "SCHEDULED"
  | "LIVE"
  | "COMPLETED"
  | "ABANDONED"
  | "CANCELLED";

export type MatchTeamSide = "TEAM_A" | "TEAM_B";

export type InningsStatus =
  | "LIVE"
  | "IN_PROGRESS"
  | "COMPLETED"
  | "DECLARED"
  | "ABANDONED";

export interface MatchTeamResponse {
  teamId: number;
  teamName: string;
  shortName: string;
  side: MatchTeamSide;
}

export interface PlayerAwardResponse {
  playerId: number;
  playerName: string;
  photoUrl: string | null;
  reason: string | null;
  finalizedByName: string | null;
  finalizedAt: string;
}

export interface MatchResponse {
  id: number;
  name: string;
  format: string;
  totalOvers: number;
  maxPlayersPerTeam: number;
  seriesId: number | null;
  seriesName: string | null;
  matchNumber: number | null;
  scheduledAt: string | null;
  venue: string | null;
  status: MatchStatus;
  abandonmentReason: string | null;
  abandonedAt: string | null;
  createdAt: string;
  teams: MatchTeamResponse[];
  manOfTheMatch?: PlayerAwardResponse | null;
}

export interface StartInningsRequest {
  inningsNumber: number;
  battingTeamId: number;
  bowlingTeamId: number;
}
export interface InningsResponse {
  id: number;
  matchId: number;
  inningsNumber: number;
  battingTeamId: number;
  battingTeamName: string;
  battingTeamShortName: string;
  bowlingTeamId: number;
  bowlingTeamName: string;
  bowlingTeamShortName: string;
  totalRuns: number;
  wickets: number;
  legalBalls: number;
  status: InningsStatus;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
}

export interface PartnershipResponse {
  id: number;
  inningsId: number;

  partnershipNumber: number;

  batterOneId: number;
  batterOneName: string;

  batterTwoId: number;
  batterTwoName: string;

  runs: number;
  balls: number;

  active: boolean;
}

export interface FallOfWicketResponse {
  id: number;
  inningsId: number;
  wicketNumber: number;
  dismissedPlayerId: number;
  dismissedPlayerName: string;
  score: number;
  overNumber: number;
  ballInOver: number;
  wicketType: WicketType;
  deliveryId: number;
  bowlerId: number;
  bowlerName: string;
}

export interface FieldingEventResponse {
  id: number;

  inningsId: number;
  deliveryId: number;

  fielderId: number;
  fielderName: string;

  dismissedPlayerId: number;
  dismissedPlayerName: string;

  wicketType: WicketType;

  createdAt: string;
}

export interface ShortRunAdjustmentResponse {
  id: number;
  inningsId: number;
  runsDeducted: number;
  reason: string | null;
  createdAt: string;
  updatedTotalRuns: number;
  reversed: boolean;
  overNumber: number | null;
}

export interface InningsScorecardResponse {
  inningsId: number;
  inningsNumber: number;

  battingTeamId: number;
  battingTeamName: string;

  bowlingTeamId: number;
  bowlingTeamName: string;

  totalRuns: number;
  wickets: number;
  legalBalls: number;
  status: string;

  batting: BattingInningsResponse[];
  bowling: BowlingInningsResponse[];
  partnerships: PartnershipResponse[];
  fallOfWickets: FallOfWicketResponse[];
  fieldingEvents: FieldingEventResponse[];
  shortRunAdjustments: ShortRunAdjustmentResponse[];
}

export interface MatchResultResponse {
  id: number;
  matchId: number;
  resultType: string;
  winningTeamId: number | null;
  winningTeamName: string | null;
  losingTeamId: number | null;
  losingTeamName: string | null;
  marginRuns: number | null;
  marginWickets: number | null;
  resultText: string | null;
}

export interface ScorecardResponse {
  matchId: number;
  matchName: string;
  seriesName: string | null;
  status: string;
  innings: InningsScorecardResponse[];
  result: MatchResultResponse | null;
  manOfTheMatch?: PlayerAwardResponse | null;
}

export interface TeamResponse {
  id: number;
  name: string;
  shortName: string;
  city: string | null;
  active: boolean;
  createdAt: string;
}

export interface LeaderboardEntryResponse {
  rank: number;
  playerId: number;
  playerName: string;
  primaryValue: number;
  secondaryValue: number;
}

export interface LeaderboardResponse {
  category: string;
  entries: LeaderboardEntryResponse[];
}

export interface DetailedBattingStatisticsResponse {
  matchesPlayed: number;
  innings: number;
  runs: number;
  ballsFaced: number;
  singles: number;
  doubles: number;
  triples: number;
  fours: number;
  sixes: number;
  dotBalls: number;
  dismissals: number;
  notOuts: number;
  average: number;
  strikeRate: number;
  dismissalTypes: Record<string, number>;
}

export interface DetailedBowlingStatisticsResponse {
  matchesPlayed: number;
  innings: number;
  ballsBowled: number;
  runsConceded: number;
  wickets: number;
  maidens: number;
  foursConceded: number;
  sixesConceded: number;
  wides: number;
  noBalls: number;
  economy: number;
  average: number;
  strikeRate: number;
  dismissalTypes: Record<string, number>;
}

export interface DetailedFieldingStatisticsResponse {
  matchesPlayed: number;
  dismissals: number;
  catches: number;
  runOuts: number;
  stumpings: number;
  otherDismissals: number;
  dismissalTypes: Record<string, number>;
}

export interface DetailedLeaderboardEntryResponse {
  playerId: number;
  playerName: string;
  batting: DetailedBattingStatisticsResponse;
  bowling: DetailedBowlingStatisticsResponse;
  fielding: DetailedFieldingStatisticsResponse;
}

export interface DetailedLeaderboardResponse {
  entries: DetailedLeaderboardEntryResponse[];
}

export interface PlayerMatchHistoryResponse {
  matchId: number;
  matchName: string;
  matchDate: string | null;
  matchStatus: MatchStatus;
  teamId: number;
  teamName: string;
  playing: boolean | null;
}

export type PlayerRole =
  | "BATTER"
  | "BOWLER"
  | "ALL_ROUNDER"
  | "WICKET_KEEPER"
  | "UNSPECIFIED";

export type BattingStyle = "RIGHT_HAND" | "LEFT_HAND";

export type BowlingStyle =
  | "RIGHT_ARM_FAST"
  | "RIGHT_ARM_MEDIUM"
  | "RIGHT_ARM_OFF_SPIN"
  | "RIGHT_ARM_LEG_SPIN"
  | "LEFT_ARM_FAST"
  | "LEFT_ARM_MEDIUM"
  | "LEFT_ARM_ORTHODOX"
  | "LEFT_ARM_WRIST_SPIN"
  | "NONE";

export interface PlayerTeamResponse {
  teamId: number;
  teamName: string;
  shortName: string;
  jerseyNumber: number | null;
  joinedAt: string | null;
  leftAt: string | null;
}

export interface PlayerResponse {
  id: number;
  firstName: string;
  lastName: string | null;
  displayName: string;
  phone: string | null;
  battingStyle: BattingStyle | null;
  bowlingStyle: BowlingStyle | null;
  role: PlayerRole;
  scope: "GLOBAL" | "LOCAL";
  active: boolean;
  createdAt: string;
  photoUrl: string | null;
  teams: PlayerTeamResponse[];
}

export interface PlayerRosterMemberResponse {
  playerId: number;
  playerName: string;
  jerseyNumber: number | null;
  playerRole: PlayerRole | null;
  captain: boolean;
}

export interface PlayerTeamPortalResponse {
  teamId: number;
  teamName: string;
  shortName: string;
  city: string | null;
  jerseyNumber: number | null;
  captain: boolean;
  roster: PlayerRosterMemberResponse[];
}

export interface PlayerPerformanceSummaryResponse {
  matchesPlayed: number;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  wickets: number;
  ballsBowled: number;
  runsConceded: number;
  catches: number;
  runOuts: number;
  stumpings: number;
}

export interface PlayerMatchPerformanceResponse {
  matchId: number;
  matchName: string;
  matchDate: string | null;
  teamName: string | null;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  wickets: number;
  ballsBowled: number;
  runsConceded: number;
  catches: number;
  runOuts: number;
  stumpings: number;
}

export interface PlayerPortalResponse {
  profile: PlayerResponse;
  teams: PlayerTeamPortalResponse[];
  matches: MatchResponse[];
  series: SeriesResponse[];
  performance: PlayerPerformanceSummaryResponse;
  recentPerformances: PlayerMatchPerformanceResponse[];
}

export type SeriesStatus =
  | "PLANNED"
  | "LIVE"
  | "COMPLETED"
  | "CANCELLED";

export interface SeriesTeamResponse {
  teamId: number;
  teamName: string;
  shortName: string;
  drawNumber: number | null;
  captainName: string | null;
}

export interface SeriesResponse {
  id: number;
  name: string;
  totalMatches: number;
  status: SeriesStatus;
  startDate: string;
  endDate: string | null;
  createdAt: string;
  teams: SeriesTeamResponse[];
  manOfTheSeries?: PlayerAwardResponse | null;
}

export interface SeriesMatchResponse {
  id: number;
  matchNumber: number | null;
  name: string;
  scheduledAt: string | null;
  venue: string | null;
  status: MatchStatus;
  teams: MatchTeamResponse[];
  resultType: string | null;
  winningTeamId: number | null;
  winningTeamName: string | null;
  resultText: string | null;
  manOfTheMatch?: PlayerAwardResponse | null;
}

export type PublicFixtureParticipantType =
  | "DRAW_TEAM"
  | "TBD"
  | "MATCH_WINNER"
  | "MATCH_LOSER"
  | "DRAW_POOL";

export interface PublicSeriesFixtureSlotResponse {
  id: number;
  side: MatchTeamSide;
  type: PublicFixtureParticipantType;
  teamId: number | null;
  teamName: string | null;
  sourceFixtureNumber: number | null;
  sourceOutcome: "WINNER" | "LOSER" | null;
}

export interface PublicSeriesFixtureResponse {
  id: number;
  seriesId: number;
  fixtureNumber: number;
  stageName: string;
  name: string;
  scheduledAt: string | null;
  venue: string | null;
  matchId: number | null;
  participants: PublicSeriesFixtureSlotResponse[];
}

export interface SeriesStandingResponse {
  teamId: number;
  teamName: string;
  shortName: string;
  played: number;
  won: number;
  lost: number;
  noResults: number;
  points: number;
}

export interface SeriesBattingLeaderResponse {
  rank: number;
  playerId: number;
  playerName: string;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
}

export interface SeriesBowlingLeaderResponse {
  rank: number;
  playerId: number;
  playerName: string;
  wickets: number;
  runsConceded: number;
  ballsBowled: number;
  maidens: number;
}

export interface SeriesFieldingLeaderResponse {
  rank: number;
  playerId: number;
  playerName: string;
  dismissals: number;
  catches: number;
  runOuts: number;
  stumpings: number;
}

export interface SeriesDetailsResponse {
  series: SeriesResponse;
  matches: SeriesMatchResponse[];
  fixtures?: PublicSeriesFixtureResponse[];
  standings: SeriesStandingResponse[];
  topBatsmen: SeriesBattingLeaderResponse[];
  topBowlers: SeriesBowlingLeaderResponse[];
  topFielders: SeriesFieldingLeaderResponse[];
}

export interface MatchLineupResponse {
  id: number;
  matchId: number;
  teamId: number;
  teamName: string;
  teamShortName: string;
  playerId: number;
  playerName: string;
  jerseyNumber: number | null;
  playing: boolean;
  captain: boolean;
  wicketKeeper: boolean;
  warnings?: string[];
}

export interface PlayingXIResponse {
  playingXIId: number;
  matchId: number;
  teamId: number;
  teamName: string;
  teamShortName: string;
  finalizedAt: string | null;
  playerCount: number;
  captainPlayerId: number;
  captainName: string;
  warnings?: string[];
}

export interface AddPlayerToMatchRequest {
  teamId: number;
  playerId: number;
  playing: boolean;
  captain: boolean;
  wicketKeeper: boolean;
}

export interface ReplaceMatchPlayerRequest {
  outPlayerId: number;
  inPlayerId: number;
}

export type ExtraType =
  | "NONE"
  | "WIDE"
  | "NO_BALL"
  | "BYE"
  | "LEG_BYE"
  | "PENALTY";

export type WicketType =
  | "BOWLED"
  | "CAUGHT"
  | "LBW"
  | "RUN_OUT"
  | "STUMPED"
  | "HIT_WICKET"
  | "RETIRED_HURT"
  | "RETIRED_OUT"
  | "OBSTRUCTING_FIELD";

export type DismissalEnd = "STRIKER" | "NON_STRIKER";

export interface InningsStateResponse {
  id: number;
  inningsId: number;
  inningsNumber: number;
  strikerId: number;
  strikerName: string;
  nonStrikerId: number;
  nonStrikerName: string;
  currentBowlerId: number;
  currentBowlerName: string;
  currentOver: number;
  legalBallsInOver: number;
}

export interface SetInningsStateRequest {
  strikerId: number;
  nonStrikerId: number;
  bowlerId: number;
}

export interface RetireHurtRequest {
  retiredPlayerId: number;
  replacementPlayerId: number;
}

export interface RecordDeliveryRequest {
  batterId: number;
  nonStrikerId: number;
  bowlerId: number;
  runsOffBat: number;
  extraType: ExtraType;
  extraRuns: number;
  wicket: boolean;
  wicketType?: WicketType;
  dismissedPlayerId?: number;
  newBatterId?: number;
  dismissalEnd?: DismissalEnd;
  fielderId?: number;
}

export type DeliveryResult =
  | "DOT_BALL"
  | "RUNS"
  | "FOUR"
  | "SIX"
  | "EXTRA"
  | "WICKET";

export interface DeliveryResponse {
  id: number;
  inningsId: number;
  inningsNumber: number;
  deliveryNumber: number;
  overNumber: number;
  ballInOver: number;
  batterId: number;
  batterName: string;
  nonStrikerId: number;
  nonStrikerName: string;
  bowlerId: number;
  bowlerName: string;
  legalDelivery: boolean;
  runsOffBat: number;
  extraRuns: number;
  totalRuns: number;
  extraType: ExtraType;
  result: DeliveryResult;
  wicket: boolean;
  wicketType: WicketType | null;
  dismissalEnd: DismissalEnd | null;
  dismissedPlayerId: number | null;
  dismissedPlayerName: string | null;
  fielderId: number | null;
  fielderName: string | null;
  inningsTotalRuns: number;
  inningsWickets: number;
  inningsLegalBalls: number;
  createdAt: string;
}

export interface BattingInningsResponse {
  id: number;
  inningsId: number;
  playerId: number;
  playerName: string;
  battingPosition: number;
  runs: number;
  ballsFaced: number;
  fours: number;
  sixes: number;
  dots: number;
  extrasFaced: number;
  dismissed: boolean;
  dismissalType: string | null;
  dismissedByPlayerId: number | null;
  dismissedByPlayerName: string | null;
}

export interface BowlingInningsResponse {
  id: number;
  inningsId: number;
  playerId: number;
  playerName: string;
  overs: string;
  ballsBowled: number;
  runsConceded: number;
  wickets: number;
  maidens: number;
  foursConceded: number;
  sixesConceded: number;
  wides: number;
  noBalls: number;
}

export type PermissionAction =
  | "VIEW"
  | "CREATE"
  | "EDIT"
  | "DELETE"
  | "APPROVE";

export type UserRole =
  | "PLAYER"
  | "VIEWER"
  | "ADMIN"
  | "SUPER_ADMIN";

export interface PermissionModuleResponse {
  id: number;
  moduleKey: string;
  moduleName: string;
  actions: PermissionAction[];
}

export interface PermissionItemResponse {
  moduleKey: string;
  moduleName: string;
  action: PermissionAction;
  roleDefault: boolean | null;
  override: boolean | null;
  effective: boolean;
}

export interface UserPermissionResponse {
  userId: number;
  email: string;
  displayName: string;
  role: UserRole;
  permissions: PermissionItemResponse[];
}

export interface RoleDefaultPermissionsResponse {
  role: UserRole;
  permissions: PermissionItemResponse[];
}

export interface RoleDefaultPermissionRequest {
  moduleKey: string;
  action: PermissionAction;
  allowed: boolean;
}

export interface PermissionOverrideRequest {
  moduleKey: string;
  action: PermissionAction;
  allowed: boolean | null;
}


