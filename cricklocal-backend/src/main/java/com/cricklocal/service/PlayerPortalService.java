package com.cricklocal.service;

import com.cricklocal.dto.MatchResponse;
import com.cricklocal.dto.PlayerMatchPerformanceResponse;
import com.cricklocal.dto.PlayerPerformanceSummaryResponse;
import com.cricklocal.dto.PlayerPortalResponse;
import com.cricklocal.dto.PlayerResponse;
import com.cricklocal.dto.PlayerRosterMemberResponse;
import com.cricklocal.dto.PlayerTeamPortalResponse;
import com.cricklocal.dto.PlayerTeamResponse;
import com.cricklocal.dto.SeriesResponse;
import com.cricklocal.entity.BattingInnings;
import com.cricklocal.entity.BowlingInnings;
import com.cricklocal.entity.FieldingEvent;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchLineup;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.SeriesParticipation;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.enums.WicketType;
import com.cricklocal.repository.BattingInningsRepository;
import com.cricklocal.repository.BowlingInningsRepository;
import com.cricklocal.repository.FieldingEventRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.SeriesParticipationRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.repository.TeamRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PlayerPortalService {

    private final PlayerDataScopeService playerDataScopeService;
    private final PlayerService playerService;
    private final TeamRepository teamRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final MatchRepository matchRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final MatchService matchService;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesParticipationRepository seriesParticipationRepository;
    private final SeriesService seriesService;
    private final BattingInningsRepository battingInningsRepository;
    private final BowlingInningsRepository bowlingInningsRepository;
    private final FieldingEventRepository fieldingEventRepository;

    public PlayerPortalService(
            PlayerDataScopeService playerDataScopeService,
            PlayerService playerService,
            TeamRepository teamRepository,
            TeamPlayerRepository teamPlayerRepository,
            MatchRepository matchRepository,
            MatchLineupRepository matchLineupRepository,
            MatchService matchService,
            SeriesTeamRepository seriesTeamRepository,
            SeriesParticipationRepository seriesParticipationRepository,
            SeriesService seriesService,
            BattingInningsRepository battingInningsRepository,
            BowlingInningsRepository bowlingInningsRepository,
            FieldingEventRepository fieldingEventRepository) {
        this.playerDataScopeService = playerDataScopeService;
        this.playerService = playerService;
        this.teamRepository = teamRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.matchRepository = matchRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.matchService = matchService;
        this.seriesTeamRepository = seriesTeamRepository;
        this.seriesParticipationRepository = seriesParticipationRepository;
        this.seriesService = seriesService;
        this.battingInningsRepository = battingInningsRepository;
        this.bowlingInningsRepository = bowlingInningsRepository;
        this.fieldingEventRepository = fieldingEventRepository;
    }

    @Transactional
    public PlayerPortalResponse getMyCricket(Authentication authentication) {
        Player player = playerDataScopeService.requireCurrentPlayer(authentication);

        PlayerResponse profile = playerService.getPlayerById(player.getId());

        List<TeamPlayer> memberships =
                teamPlayerRepository.findByPlayerAndActiveTrue(player)
                        .stream()
                        .filter(membership ->
                                Boolean.TRUE.equals(membership.getTeam().getActive()))
                        .toList();

        List<Long> teamIds = memberships.stream()
                .map(membership -> membership.getTeam().getId())
                .distinct()
                .toList();

        List<PlayerTeamPortalResponse> teams = buildTeams(memberships);

        Set<Long> matchIds = new LinkedHashSet<>();
        for (Match match : matchRepository.findMatchesForActivePlayerTeams(player)) {
            matchIds.add(match.getId());
        }

        List<MatchLineup> personalMatchHistory =
                matchLineupRepository.findPlayerMatchHistory(player);
        for (MatchLineup lineup : personalMatchHistory) {
            matchIds.add(lineup.getMatch().getId());
        }

        List<MatchResponse> matches = matchIds.stream()
                .map(matchService::getMatchById)
                .sorted(Comparator.comparing(
                        MatchResponse::getScheduledAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Set<Long> seriesIds = new LinkedHashSet<>();
        if (!teamIds.isEmpty()) {
            for (SeriesTeam membership :
                    seriesTeamRepository.findByTeam_IdIn(teamIds)) {
                seriesIds.add(membership.getSeries().getId());
            }
        }

        // Include competitions from the player's historical match appearances,
        // even when the player is no longer on that team's active roster.
        for (Match match : matchRepository.findAllById(matchIds)) {
            if (match.getSeries() != null) {
                seriesIds.add(match.getSeries().getId());
            }
        }

        for (SeriesParticipation participation :
                seriesParticipationRepository.findByPlayerAndActiveTrue(player)) {
            seriesIds.add(participation.getSeries().getId());
        }

        List<SeriesResponse> series = seriesIds.stream()
                .map(seriesService::getSeriesById)
                .sorted(Comparator.comparing(
                        SeriesResponse::getStartDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        PerformanceData performanceData = buildPerformance(player, personalMatchHistory);

        return new PlayerPortalResponse(
                profile,
                teams,
                matches,
                series,
                performanceData.summary(),
                performanceData.recentMatches()
        );
    }

    private List<PlayerTeamPortalResponse> buildTeams(
            List<TeamPlayer> memberships) {

        List<PlayerTeamPortalResponse> result = new ArrayList<>();

        for (TeamPlayer membership : memberships) {
            Team team = membership.getTeam();

            List<PlayerRosterMemberResponse> roster =
                    teamPlayerRepository.findActivePublicRosterByTeamId(team.getId())
                            .stream()
                            .map(teamPlayer -> new PlayerRosterMemberResponse(
                                    teamPlayer.getPlayer().getId(),
                                    teamPlayer.getPlayer().getDisplayName(),
                                    teamPlayer.getJerseyNumber(),
                                    teamPlayer.getPlayer().getRole() == null
                                            ? null
                                            : teamPlayer.getPlayer().getRole().name(),
                                    team.getCaptain() != null
                                            && team.getCaptain().getId()
                                                    .equals(teamPlayer.getId())
                            ))
                            .toList();

            result.add(new PlayerTeamPortalResponse(
                    team.getId(),
                    team.getName(),
                    team.getShortName(),
                    team.getCity(),
                    membership.getJerseyNumber(),
                    team.getCaptain() != null
                            && team.getCaptain().getId().equals(membership.getId()),
                    roster
            ));
        }

        return result;
    }

    private PerformanceData buildPerformance(
            Player player,
            List<MatchLineup> personalMatchHistory) {

        List<BattingInnings> battingRows =
                battingInningsRepository.findByPlayer(player);
        List<BowlingInnings> bowlingRows =
                bowlingInningsRepository.findByPlayer(player);
        List<FieldingEvent> fieldingEvents =
                fieldingEventRepository.findByFielderOrderByIdAsc(player);

        Set<Long> matchesPlayed = personalMatchHistory.stream()
                .map(lineup -> lineup.getMatch().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        for (BattingInnings batting : battingRows) {
            matchesPlayed.add(batting.getInnings().getMatch().getId());
        }
        for (BowlingInnings bowling : bowlingRows) {
            matchesPlayed.add(bowling.getInnings().getMatch().getId());
        }
        for (FieldingEvent event : fieldingEvents) {
            matchesPlayed.add(event.getInnings().getMatch().getId());
        }

        long runs = 0;
        long ballsFaced = 0;
        long fours = 0;
        long sixes = 0;

        Map<Long, PerformanceAccumulator> perMatch = new LinkedHashMap<>();

        for (BattingInnings batting : battingRows) {
            runs += value(batting.getRuns());
            ballsFaced += value(batting.getBallsFaced());
            fours += value(batting.getFours());
            sixes += value(batting.getSixes());

            Match match = batting.getInnings().getMatch();
            PerformanceAccumulator row = accumulator(perMatch, match);
            row.runs += value(batting.getRuns());
            row.ballsFaced += value(batting.getBallsFaced());
            row.fours += value(batting.getFours());
            row.sixes += value(batting.getSixes());
            if (row.teamName == null && batting.getInnings().getBattingTeam() != null) {
                row.teamName = batting.getInnings().getBattingTeam().getName();
            }
        }

        long wickets = 0;
        long ballsBowled = 0;
        long runsConceded = 0;

        for (BowlingInnings bowling : bowlingRows) {
            wickets += value(bowling.getWickets());
            ballsBowled += value(bowling.getBallsBowled());
            runsConceded += value(bowling.getRunsConceded());

            Match match = bowling.getInnings().getMatch();
            PerformanceAccumulator row = accumulator(perMatch, match);
            row.wickets += value(bowling.getWickets());
            row.ballsBowled += value(bowling.getBallsBowled());
            row.runsConceded += value(bowling.getRunsConceded());
            if (row.teamName == null && bowling.getInnings().getBowlingTeam() != null) {
                row.teamName = bowling.getInnings().getBowlingTeam().getName();
            }
        }

        long catches = 0;
        long runOuts = 0;
        long stumpings = 0;

        for (FieldingEvent event : fieldingEvents) {
            Match match = event.getInnings().getMatch();
            PerformanceAccumulator row = accumulator(perMatch, match);

            if (event.getWicketType() == WicketType.CAUGHT) {
                catches++;
                row.catches++;
            } else if (event.getWicketType() == WicketType.RUN_OUT) {
                runOuts++;
                row.runOuts++;
            } else if (event.getWicketType() == WicketType.STUMPED) {
                stumpings++;
                row.stumpings++;
            }
        }

        PlayerPerformanceSummaryResponse summary =
                new PlayerPerformanceSummaryResponse(
                        matchesPlayed.size(),
                        runs,
                        ballsFaced,
                        fours,
                        sixes,
                        wickets,
                        ballsBowled,
                        runsConceded,
                        catches,
                        runOuts,
                        stumpings
                );

        List<PlayerMatchPerformanceResponse> recent = perMatch.values()
                .stream()
                .sorted(Comparator.comparing(
                        PerformanceAccumulator::matchDate,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(8)
                .map(PerformanceAccumulator::toResponse)
                .toList();

        return new PerformanceData(summary, recent);
    }

    private PerformanceAccumulator accumulator(
            Map<Long, PerformanceAccumulator> rows,
            Match match) {
        return rows.computeIfAbsent(
                match.getId(),
                ignored -> new PerformanceAccumulator(match)
        );
    }

    private long value(Integer number) {
        return number == null ? 0L : number.longValue();
    }

    private record PerformanceData(
            PlayerPerformanceSummaryResponse summary,
            List<PlayerMatchPerformanceResponse> recentMatches) {
    }

    private static final class PerformanceAccumulator {
        private final Long matchId;
        private final String matchName;
        private final Instant matchDate;
        private String teamName;
        private long runs;
        private long ballsFaced;
        private long fours;
        private long sixes;
        private long wickets;
        private long ballsBowled;
        private long runsConceded;
        private long catches;
        private long runOuts;
        private long stumpings;

        private PerformanceAccumulator(Match match) {
            this.matchId = match.getId();
            this.matchName = match.getName();
            this.matchDate = match.getScheduledAt();
        }

        private Instant matchDate() {
            return matchDate;
        }

        private PlayerMatchPerformanceResponse toResponse() {
            return new PlayerMatchPerformanceResponse(
                    matchId,
                    matchName,
                    matchDate,
                    teamName,
                    runs,
                    ballsFaced,
                    fours,
                    sixes,
                    wickets,
                    ballsBowled,
                    runsConceded,
                    catches,
                    runOuts,
                    stumpings
            );
        }
    }
}
