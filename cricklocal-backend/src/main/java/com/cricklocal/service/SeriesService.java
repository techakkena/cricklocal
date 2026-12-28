package com.cricklocal.service;

import com.cricklocal.dto.AddTeamToSeriesRequest;
import com.cricklocal.dto.SeriesDetailsResponse;
import com.cricklocal.dto.SeriesMatchResponse;
import com.cricklocal.dto.SeriesResponse;
import com.cricklocal.dto.SeriesStandingResponse;
import com.cricklocal.dto.SeriesTeamResponse;
import com.cricklocal.dto.MatchTeamResponse;
import com.cricklocal.dto.UpdateSeriesRequest;
import com.cricklocal.dto.SeriesBattingLeaderResponse;
import com.cricklocal.dto.SeriesBowlingLeaderResponse;
import com.cricklocal.dto.SeriesFieldingLeaderResponse;
import com.cricklocal.dto.UpdateSeriesDrawRequest;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchResult;
import com.cricklocal.entity.MatchTeam;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.SeriesStage;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesFixtureSlot;
import com.cricklocal.enums.FixtureParticipantType;
import com.cricklocal.enums.MatchResultType;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.repository.SeriesFixtureRepository;
import com.cricklocal.repository.SeriesFixtureSlotRepository;
import com.cricklocal.repository.SeriesStageRepository;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.MatchResultRepository;
import com.cricklocal.repository.MatchTeamRepository;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.BattingInningsRepository;
import com.cricklocal.repository.BowlingInningsRepository;
import com.cricklocal.repository.FieldingEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

@Service
public class SeriesService {

    private static final int WIN_POINTS = 2;
    private static final int NO_RESULT_POINTS = 1;

    private final SeriesRepository seriesRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final TeamRepository teamRepository;
    private final MatchRepository matchRepository;
    private final MatchTeamRepository matchTeamRepository;
    private final MatchResultRepository matchResultRepository;
    private final SeriesStatusService seriesStatusService;
    private final BattingInningsRepository battingInningsRepository;
    private final BowlingInningsRepository bowlingInningsRepository;
    private final FieldingEventRepository fieldingEventRepository;
    private final SeriesStageRepository seriesStageRepository;
    private final SeriesFixtureRepository seriesFixtureRepository;
    private final SeriesFixtureSlotRepository seriesFixtureSlotRepository;
    private final MatchService matchService;

    public SeriesService(
            SeriesRepository seriesRepository,
            SeriesTeamRepository seriesTeamRepository,
            TeamRepository teamRepository,
            MatchRepository matchRepository,
            MatchTeamRepository matchTeamRepository,
            MatchResultRepository matchResultRepository,
            SeriesStatusService seriesStatusService,
            BattingInningsRepository battingInningsRepository,
            BowlingInningsRepository bowlingInningsRepository,
            FieldingEventRepository fieldingEventRepository,
            SeriesStageRepository seriesStageRepository,
            SeriesFixtureRepository seriesFixtureRepository,
            SeriesFixtureSlotRepository seriesFixtureSlotRepository,
            MatchService matchService) {
        this.seriesRepository = seriesRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.teamRepository = teamRepository;
        this.matchRepository = matchRepository;
        this.matchTeamRepository = matchTeamRepository;
        this.matchResultRepository = matchResultRepository;
        this.seriesStatusService = seriesStatusService;
        this.battingInningsRepository = battingInningsRepository;
        this.bowlingInningsRepository = bowlingInningsRepository;
        this.fieldingEventRepository = fieldingEventRepository;
        this.seriesStageRepository = seriesStageRepository;
        this.seriesFixtureRepository = seriesFixtureRepository;
        this.seriesFixtureSlotRepository = seriesFixtureSlotRepository;
        this.matchService = matchService;
    }

    @Transactional
    public SeriesResponse createSeries(com.cricklocal.dto.CreateSeriesRequest request) {
        validateDates(request.getStartDate(), request.getEndDate());

        Series series = new Series();
        series.setName(request.getName().trim());
        series.setTotalMatches(request.getTotalMatches());
        series.setStartDate(request.getStartDate());
        series.setEndDate(request.getEndDate());

        return toSeriesResponse(seriesRepository.save(series));
    }

    @Transactional
    public List<SeriesResponse> getAllSeries() {
        seriesStatusService.refreshAllSeriesStatuses();
        return seriesRepository.findAll()
                .stream()
                .map(this::toSeriesResponse)
                .toList();
    }

    @Transactional
    public SeriesResponse getSeriesById(Long seriesId) {
        Series series = findSeries(seriesId);
        seriesStatusService.refreshForSeries(series);
        return toSeriesResponse(series);
    }

    @Transactional
    public SeriesResponse updateSeries(
            Long seriesId,
            UpdateSeriesRequest request) {
        Series series = findSeries(seriesId);
        validateDates(request.getStartDate(), request.getEndDate());

        List<Match> existingMatches =
                matchRepository.findBySeriesOrderByMatchNumberAsc(series);

        if (series.getStatus() == SeriesStatus.COMPLETED
                && !request.getTotalMatches().equals(series.getTotalMatches())) {
            throw new IllegalArgumentException(
                    "The total match count cannot be changed after a series is completed");
        }

        if (request.getTotalMatches() < existingMatches.size()) {
            throw new IllegalArgumentException(
                    "Total matches cannot be less than the number of fixtures already created ("
                            + existingMatches.size() + ")");
        }

        boolean hasOutOfRangeMatchNumber = existingMatches.stream()
                .anyMatch(match -> match.getMatchNumber() != null
                        && match.getMatchNumber() > request.getTotalMatches());

        if (hasOutOfRangeMatchNumber) {
            throw new IllegalArgumentException(
                    "Total matches cannot be lower than an existing fixture number");
        }

        series.setName(request.getName().trim());
        series.setTotalMatches(request.getTotalMatches());
        series.setStartDate(request.getStartDate());
        series.setEndDate(request.getEndDate());

        Series saved = seriesRepository.save(series);
        seriesStatusService.refreshForSeries(saved);
        return toSeriesResponse(saved);
    }

    @Transactional
    public SeriesResponse deactivateSeries(Long seriesId) {
        Series series = findSeries(seriesId);

        if (series.getStatus() == SeriesStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "A completed series cannot be deactivated");
        }

        series.setStatus(SeriesStatus.CANCELLED);
        return toSeriesResponse(seriesRepository.save(series));
    }

    @Transactional
    public SeriesDetailsResponse getSeriesDetails(Long seriesId) {
        Series series = findSeries(seriesId);
        seriesStatusService.refreshForSeries(series);

        List<Match> matches =
                matchRepository.findBySeriesOrderByMatchNumberAsc(series);

        Map<Long, SeriesStandingResponse> standingsByTeam =
                new LinkedHashMap<>();

        for (SeriesTeam seriesTeam : seriesTeamRepository.findBySeries(series)) {
            Team team = seriesTeam.getTeam();
            SeriesStandingResponse standing = new SeriesStandingResponse();
            standing.setTeamId(team.getId());
            standing.setTeamName(team.getName());
            standing.setShortName(team.getShortName());
            standingsByTeam.put(team.getId(), standing);
        }

        List<SeriesMatchResponse> matchResponses = new ArrayList<>();

        for (Match match : matches) {
            List<MatchTeam> matchTeams = matchTeamRepository.findByMatch(match);
            MatchResult result = matchResultRepository.findByMatch(match).orElse(null);

            SeriesMatchResponse matchResponse = toSeriesMatchResponse(
                    match, matchTeams, result);
            matchResponses.add(matchResponse);

            boolean matchFinal = match.getStatus() == MatchStatus.COMPLETED
                    || match.getStatus() == MatchStatus.ABANDONED;

            if (!matchFinal) {
                continue;
            }

            for (MatchTeam matchTeam : matchTeams) {
                SeriesStandingResponse standing =
                        standingsByTeam.get(matchTeam.getTeam().getId());
                if (standing != null) {
                    standing.setPlayed(standing.getPlayed() + 1);
                }
            }

            MatchResultType resultType =
                    result == null ? null : result.getResultType();

            boolean noResult = match.getStatus() == MatchStatus.ABANDONED
                    || resultType == MatchResultType.ABANDONED
                    || resultType == MatchResultType.NO_RESULT
                    || resultType == MatchResultType.TIE;

            if (noResult) {
                for (MatchTeam matchTeam : matchTeams) {
                    SeriesStandingResponse standing =
                            standingsByTeam.get(matchTeam.getTeam().getId());
                    if (standing != null) {
                        standing.setNoResults(standing.getNoResults() + 1);
                        standing.setPoints(
                                standing.getPoints() + NO_RESULT_POINTS);
                    }
                }
            } else if (result != null && result.getWinningTeam() != null) {
                Long winnerId = result.getWinningTeam().getId();

                for (MatchTeam matchTeam : matchTeams) {
                    SeriesStandingResponse standing =
                            standingsByTeam.get(matchTeam.getTeam().getId());
                    if (standing == null) {
                        continue;
                    }

                    if (matchTeam.getTeam().getId().equals(winnerId)) {
                        standing.setWon(standing.getWon() + 1);
                        standing.setPoints(standing.getPoints() + WIN_POINTS);
                    } else {
                        standing.setLost(standing.getLost() + 1);
                    }
                }
            }
        }

        List<SeriesStandingResponse> standings = standingsByTeam.values()
                .stream()
                .sorted(
                        Comparator.comparingInt(SeriesStandingResponse::getPoints)
                                .reversed()
                                .thenComparing(
                                        Comparator.comparingInt(
                                                SeriesStandingResponse::getWon)
                                                .reversed())
                                .thenComparing(SeriesStandingResponse::getTeamName)
                )
                .toList();

        SeriesDetailsResponse response = new SeriesDetailsResponse();
        response.setSeries(toSeriesResponse(series));
        response.setMatches(matchResponses);
        response.setStandings(standings);
        response.setTopBatsmen(getTopSeriesBatsmen(seriesId));
        response.setTopBowlers(getTopSeriesBowlers(seriesId));
        response.setTopFielders(getTopSeriesFielders(seriesId));
        return response;
    }

    private List<SeriesBattingLeaderResponse> getTopSeriesBatsmen(Long seriesId) {
        List<Object[]> rows = battingInningsRepository.findTopSeriesBatsmen(
                seriesId, MatchStatus.COMPLETED, PageRequest.of(0, 5));

        List<SeriesBattingLeaderResponse> result = new ArrayList<>();
        long rank = 1;

        for (Object[] row : rows) {
            result.add(new SeriesBattingLeaderResponse(
                    rank++,
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).longValue(),
                    ((Number) row[5]).longValue()
            ));
        }
        return result;
    }

    private List<SeriesBowlingLeaderResponse> getTopSeriesBowlers(Long seriesId) {
        List<Object[]> rows = bowlingInningsRepository.findTopSeriesBowlers(
                seriesId, MatchStatus.COMPLETED, PageRequest.of(0, 5));

        List<SeriesBowlingLeaderResponse> result = new ArrayList<>();
        long rank = 1;

        for (Object[] row : rows) {
            result.add(new SeriesBowlingLeaderResponse(
                    rank++,
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).longValue(),
                    ((Number) row[5]).longValue()
            ));
        }
        return result;
    }

    private List<SeriesFieldingLeaderResponse> getTopSeriesFielders(Long seriesId) {
        List<Object[]> rows = fieldingEventRepository.findTopSeriesFielders(
                seriesId, MatchStatus.COMPLETED, PageRequest.of(0, 5));

        List<SeriesFieldingLeaderResponse> result = new ArrayList<>();
        long rank = 1;

        for (Object[] row : rows) {
            result.add(new SeriesFieldingLeaderResponse(
                    rank++,
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue(),
                    ((Number) row[4]).longValue(),
                    ((Number) row[5]).longValue()
            ));
        }
        return result;
    }

    @Transactional
    public SeriesResponse updateSeriesDraw(
            Long seriesId,
            UpdateSeriesDrawRequest request) {

        Series series = findSeries(seriesId);

        if (series.getStatus() == SeriesStatus.COMPLETED
                || series.getStatus() == SeriesStatus.CANCELLED) {
            throw new IllegalArgumentException(
                    "Draw cannot be changed after series completion or cancellation");
        }

        List<SeriesTeam> seriesTeams =
                seriesTeamRepository.findBySeries(series);

        if (seriesTeams.isEmpty()) {
            throw new IllegalArgumentException(
                    "Add participating teams before arranging the draw");
        }

        if (request.assignments().size() != seriesTeams.size()) {
            throw new IllegalArgumentException(
                    "Draw must contain every participating team exactly once");
        }

        Map<Long, Integer> drawByTeam = new HashMap<>();
        Set<Integer> usedNumbers = new HashSet<>();

        for (UpdateSeriesDrawRequest.Assignment assignment
                : request.assignments()) {

            if (assignment.teamId() == null
                    || assignment.drawNumber() == null
                    || assignment.drawNumber() < 1) {
                throw new IllegalArgumentException(
                        "Every team must have a valid positive draw number");
            }

            if (drawByTeam.putIfAbsent(
                    assignment.teamId(),
                    assignment.drawNumber()) != null) {
                throw new IllegalArgumentException(
                        "A team cannot appear more than once in the draw");
            }

            if (!usedNumbers.add(assignment.drawNumber())) {
                throw new IllegalArgumentException(
                        "Draw numbers cannot be duplicated");
            }
        }

        Set<Long> participatingTeamIds = new HashSet<>();

        for (SeriesTeam seriesTeam : seriesTeams) {
            participatingTeamIds.add(seriesTeam.getTeam().getId());
        }

        if (!participatingTeamIds.equals(drawByTeam.keySet())) {
            throw new IllegalArgumentException(
                    "Draw contains a team that does not belong to this series, "
                            + "or a participating team is missing");
        }

        for (int number = 1; number <= seriesTeams.size(); number++) {
            if (!usedNumbers.contains(number)) {
                throw new IllegalArgumentException(
                        "Draw numbers must be consecutive, starting from 1");
            }
        }

        /*
        * Clear the existing values first so that changing or swapping
        * draw positions cannot violate the unique database constraint.
        */
        seriesTeams.forEach(team -> team.setDrawNumber(null));
        seriesTeamRepository.saveAllAndFlush(seriesTeams);

        for (SeriesTeam seriesTeam : seriesTeams) {
            Long teamId = seriesTeam.getTeam().getId();
            seriesTeam.setDrawNumber(drawByTeam.get(teamId));
        }

        seriesTeamRepository.saveAllAndFlush(seriesTeams);

        return toSeriesResponse(series);
    }

    @Transactional
    public SeriesResponse addTeamToSeries(
            Long seriesId,
            AddTeamToSeriesRequest request) {
        Series series = findSeries(seriesId);

        if (series.getStatus() == SeriesStatus.COMPLETED
                || series.getStatus() == SeriesStatus.CANCELLED) {
            throw new IllegalArgumentException(
                    "Teams cannot be changed after a series is completed or deactivated");
        }

        Team team = teamRepository.findById(request.getTeamId())
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));

        if (seriesTeamRepository.existsBySeriesAndTeam(series, team)) {
            throw new IllegalArgumentException(
                    "Team is already part of this series");
        }

        SeriesTeam seriesTeam = new SeriesTeam();
        seriesTeam.setSeries(series);
        seriesTeam.setTeam(team);

        // Automatically assign the first configured stage to newly added teams.
        List<SeriesStage> configuredStages =
                seriesStageRepository.findBySeriesOrderByStageNumberAsc(series);

        if (!configuredStages.isEmpty()) {
            seriesTeam.setEntryStage(configuredStages.get(0));
        }

        seriesTeamRepository.save(seriesTeam);

        return toSeriesResponse(series);
    }
    @Transactional
    public SeriesResponse withdrawTeamFromSeries(
            Long seriesId,
            Long teamId) {

        Series series = findSeries(seriesId);

        // Do not permit changes to completed or cancelled series.
        if (series.getStatus() == SeriesStatus.COMPLETED
                || series.getStatus() == SeriesStatus.CANCELLED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Teams cannot be withdrawn from a completed or cancelled series."
            );
        }

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Team not found"));

        SeriesTeam registration = seriesTeamRepository
                .findBySeriesAndTeam(series, team)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Team is not registered in this series"));

        // Collect scheduled matches involving this team.
        Map<Long, Match> matchesToDelete = new LinkedHashMap<>();

        List<Match> seriesMatches =
                matchRepository.findBySeriesOrderByMatchNumberAsc(series);

        for (Match match : seriesMatches) {

            boolean teamParticipates = matchTeamRepository
                    .findByMatch(match)
                    .stream()
                    .anyMatch(mt -> mt.getTeam().getId().equals(teamId));

            if (teamParticipates) {
                matchesToDelete.put(match.getId(), match);
            }
        }

        // Lock the fixtures and find any additional scheduled matches.
        List<SeriesFixture> lockedFixtures = new ArrayList<>();

        List<SeriesFixture> fixtures =
                seriesFixtureRepository.findBySeriesOrderByFixtureNumberAsc(series);

        for (SeriesFixture fixture : fixtures) {

            SeriesFixture lockedFixture = seriesFixtureRepository
                    .findByIdForUpdate(fixture.getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Fixture not found"));

            lockedFixtures.add(lockedFixture);

            List<SeriesFixtureSlot> slots =
                    seriesFixtureSlotRepository
                            .findByFixtureOrderBySideAsc(lockedFixture);

            boolean teamAssigned = slots.stream()
                    .anyMatch(slot -> slot.getTeam() != null
                            && slot.getTeam().getId().equals(teamId));

            if (teamAssigned && lockedFixture.getMatch() != null) {

                Match fixtureMatch = lockedFixture.getMatch();

                matchesToDelete.put(
                        fixtureMatch.getId(),
                        fixtureMatch
                );
            }
        }

        // Check ALL affected matches before deleting anything.
        for (Match match : matchesToDelete.values()) {

            if (match.getStatus() != MatchStatus.SCHEDULED) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This team cannot be withdrawn because it has already participated "
                                + "in a match that has started or reached a final status."
                );
            }
        }

        // Delete only affected scheduled matches.
        // MatchService also checks for scoring data and fixture dependencies.
        for (Match match : matchesToDelete.values()) {
            matchService.deleteMatch(match.getId());
        }

        // Remove the team from affected future fixture slots.
        for (SeriesFixture fixture : lockedFixtures) {

            List<SeriesFixtureSlot> slots =
                    seriesFixtureSlotRepository
                            .findByFixtureOrderBySideAsc(fixture);

            for (SeriesFixtureSlot slot : slots) {

                if (slot.getTeam() == null
                        || !slot.getTeam().getId().equals(teamId)) {
                    continue;
                }

                slot.setTeam(null);
                slot.setDrawConfirmed(false);

                if (slot.getParticipantType()
                        == FixtureParticipantType.DRAW_TEAM) {

                    // Require this fixture position to be reassigned.
                    slot.setParticipantType(FixtureParticipantType.TBD);
                    slot.setSourceFixture(null);
                    slot.setSourceOutcome(null);
                }

                // DRAW_POOL options and MATCH_WINNER/MATCH_LOSER
                // progression definitions are preserved.
                seriesFixtureSlotRepository.save(slot);
            }
        }

        // Remove only the team's registration in this series.
        seriesTeamRepository.delete(registration);
        seriesTeamRepository.flush();

        // Maintain consecutive draw numbers when a complete draw existed.
        List<SeriesTeam> remainingTeams =
                seriesTeamRepository.findBySeries(series);

        boolean anyDrawAssigned = remainingTeams.stream()
                .anyMatch(st -> st.getDrawNumber() != null);

        boolean completeDraw = !remainingTeams.isEmpty()
                && remainingTeams.stream()
                        .allMatch(st -> st.getDrawNumber() != null);

        if (completeDraw) {

            remainingTeams.sort(
                    Comparator.comparing(SeriesTeam::getDrawNumber));

            // Clear first to avoid unique-constraint conflicts.
            remainingTeams.forEach(st -> st.setDrawNumber(null));
            seriesTeamRepository.saveAllAndFlush(remainingTeams);

            for (int i = 0; i < remainingTeams.size(); i++) {
                remainingTeams.get(i).setDrawNumber(i + 1);
            }

            seriesTeamRepository.saveAllAndFlush(remainingTeams);

        } else if (anyDrawAssigned) {

            // Incomplete draw must be arranged again.
            remainingTeams.forEach(st -> st.setDrawNumber(null));
            seriesTeamRepository.saveAllAndFlush(remainingTeams);
        }

        // Refresh series status.
        seriesStatusService.refreshForSeries(series);

        return toSeriesResponse(series);
    }

    private Series findSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found"));
    }

    private void validateDates(
            java.time.LocalDate startDate,
            java.time.LocalDate endDate) {
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "End date cannot be before start date");
        }
    }

    private SeriesResponse toSeriesResponse(Series series) {
        SeriesResponse response = new SeriesResponse();
        response.setId(series.getId());
        response.setName(series.getName());
        response.setTotalMatches(series.getTotalMatches());
        response.setStatus(series.getStatus());
        response.setStartDate(series.getStartDate());
        response.setEndDate(series.getEndDate());
        response.setCreatedAt(series.getCreatedAt());
        response.setManOfTheSeries(com.cricklocal.dto.PlayerAwardResponse.from(
                series.getManOfTheSeries(),
                series.getManOfTheSeriesReason(),
                series.getManOfTheSeriesFinalizedBy(),
                series.getManOfTheSeriesFinalizedAt()));

        List<SeriesTeamResponse> teams =
                seriesTeamRepository.findBySeries(series)
                        .stream()
                        .sorted(
                            Comparator.comparing(
                                SeriesTeam::getDrawNumber,
                                Comparator.nullsLast(Comparator.naturalOrder())
                            )
                        )
                        .map(this::toSeriesTeamResponse)
                        .toList();

        response.setTeams(teams);
        return response;
    }

    private SeriesTeamResponse toSeriesTeamResponse(SeriesTeam seriesTeam) {
        SeriesTeamResponse response = new SeriesTeamResponse();

        Team team = seriesTeam.getTeam();

        response.setTeamId(team.getId());
        response.setTeamName(team.getName());
        response.setShortName(team.getShortName());
        response.setDrawNumber(seriesTeam.getDrawNumber());

        if (team.getCaptain() != null
                && team.getCaptain().getPlayer() != null) {
            response.setCaptainName(
                    team.getCaptain().getPlayer().getDisplayName()
            );
        }

        return response;
    }

    private SeriesMatchResponse toSeriesMatchResponse(
            Match match,
            List<MatchTeam> matchTeams,
            MatchResult result) {
        SeriesMatchResponse response = new SeriesMatchResponse();
        response.setId(match.getId());
        response.setMatchNumber(match.getMatchNumber());
        response.setName(match.getName());
        response.setScheduledAt(match.getScheduledAt());
        response.setVenue(match.getVenue());
        response.setStatus(match.getStatus());
        response.setManOfTheMatch(com.cricklocal.dto.PlayerAwardResponse.from(
                match.getManOfTheMatch(),
                match.getManOfTheMatchReason(),
                match.getManOfTheMatchFinalizedBy(),
                match.getManOfTheMatchFinalizedAt()));

        response.setTeams(matchTeams.stream()
                .map(this::toMatchTeamResponse)
                .toList());

        if (result != null) {
            response.setResultType(result.getResultType());
            if (result.getWinningTeam() != null) {
                response.setWinningTeamId(result.getWinningTeam().getId());
                response.setWinningTeamName(result.getWinningTeam().getName());
            }
            response.setResultText(result.getResultText());
        } else if (match.getStatus() == MatchStatus.ABANDONED
                && match.getAbandonmentReason() != null) {
            String reason = match.getAbandonmentReason()
                    .replaceAll("(?i)\\bappropriate\\b", "inappropriate");
            response.setResultText("Abandoned: " + reason);
        }

        return response;
    }

    private MatchTeamResponse toMatchTeamResponse(MatchTeam matchTeam) {
        MatchTeamResponse response = new MatchTeamResponse();
        response.setTeamId(matchTeam.getTeam().getId());
        response.setTeamName(matchTeam.getTeam().getName());
        response.setShortName(matchTeam.getTeam().getShortName());
        response.setSide(matchTeam.getSide());
        return response;
    }
}
