package com.cricklocal.service;

import com.cricklocal.dto.AddTeamToSeriesRequest;
import com.cricklocal.dto.SeriesDetailsResponse;
import com.cricklocal.dto.SeriesMatchResponse;
import com.cricklocal.dto.SeriesResponse;
import com.cricklocal.dto.SeriesStandingResponse;
import com.cricklocal.dto.SeriesTeamResponse;
import com.cricklocal.dto.MatchTeamResponse;
import com.cricklocal.dto.UpdateSeriesRequest;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchResult;
import com.cricklocal.entity.MatchTeam;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.enums.MatchResultType;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.MatchResultRepository;
import com.cricklocal.repository.MatchTeamRepository;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    public SeriesService(
            SeriesRepository seriesRepository,
            SeriesTeamRepository seriesTeamRepository,
            TeamRepository teamRepository,
            MatchRepository matchRepository,
            MatchTeamRepository matchTeamRepository,
            MatchResultRepository matchResultRepository,
            SeriesStatusService seriesStatusService) {
        this.seriesRepository = seriesRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.teamRepository = teamRepository;
        this.matchRepository = matchRepository;
        this.matchTeamRepository = matchTeamRepository;
        this.matchResultRepository = matchResultRepository;
        this.seriesStatusService = seriesStatusService;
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
        return response;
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
        seriesTeamRepository.save(seriesTeam);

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

        List<SeriesTeamResponse> teams = seriesTeamRepository.findBySeries(series)
                .stream()
                .map(this::toSeriesTeamResponse)
                .toList();

        response.setTeams(teams);
        return response;
    }

    private SeriesTeamResponse toSeriesTeamResponse(SeriesTeam seriesTeam) {
        SeriesTeamResponse response = new SeriesTeamResponse();
        response.setTeamId(seriesTeam.getTeam().getId());
        response.setTeamName(seriesTeam.getTeam().getName());
        response.setShortName(seriesTeam.getTeam().getShortName());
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
            response.setResultText("Abandoned: " + match.getAbandonmentReason());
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
