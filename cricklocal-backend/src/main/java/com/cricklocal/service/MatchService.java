package com.cricklocal.service;

import com.cricklocal.dto.CreateMatchRequest;
import com.cricklocal.dto.MatchResponse;
import com.cricklocal.dto.MatchTeamResponse;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.http.HttpStatus;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.enums.MatchTeamSide;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.MatchTeamRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.PlayingXIRepository;
import com.cricklocal.repository.SeriesFixtureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.entity.Series;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.SeriesTeamRepository;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final MatchTeamRepository matchTeamRepository;
    private final TeamRepository teamRepository;
    private final SeriesRepository seriesRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesStatusService seriesStatusService;
    private final MatchLineupRepository matchLineupRepository;
    private final PlayingXIRepository playingXIRepository;
    private final SeriesFixtureRepository seriesFixtureRepository;
    private final JdbcTemplate jdbcTemplate;

    public MatchService(
        MatchRepository matchRepository,
        MatchTeamRepository matchTeamRepository,
        TeamRepository teamRepository,
        SeriesRepository seriesRepository,
        SeriesTeamRepository seriesTeamRepository,
        SeriesStatusService seriesStatusService,
        MatchLineupRepository matchLineupRepository,
        PlayingXIRepository playingXIRepository,
        SeriesFixtureRepository seriesFixtureRepository,
        JdbcTemplate jdbcTemplate) {

        this.matchRepository = matchRepository;
        this.matchTeamRepository = matchTeamRepository;
        this.teamRepository = teamRepository;
        this.seriesRepository = seriesRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.seriesStatusService = seriesStatusService;
        this.matchLineupRepository = matchLineupRepository;
        this.playingXIRepository = playingXIRepository;
        this.seriesFixtureRepository = seriesFixtureRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Match createMatch(CreateMatchRequest request) {

        if (request.getTeamAId().equals(request.getTeamBId())) {
            throw new IllegalArgumentException(
                    "Team A and Team B must be different");
        }

        Team teamA = teamRepository.findById(request.getTeamAId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                            "Team A not found"));

        Team teamB = teamRepository.findById(request.getTeamBId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Team B not found"));

        Series series = null;

        if (request.getSeriesId() != null) {

            series = seriesRepository.findById(request.getSeriesId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Series not found"));

            if (series.getStatus() == SeriesStatus.COMPLETED
                    || series.getStatus() == SeriesStatus.CANCELLED) {
                throw new IllegalArgumentException(
                        "Cannot add a fixture to a completed or deactivated series");
            }

            if (request.getMatchNumber() == null) {
                throw new IllegalArgumentException(
                        "Match number is required for a series match");
            }

            if (request.getMatchNumber() < 1
                    || request.getMatchNumber() > series.getTotalMatches()) {

                throw new IllegalArgumentException(
                        "Match number must be between 1 and "
                                + series.getTotalMatches());
            }

            if (matchRepository.existsBySeriesAndMatchNumber(
                    series,
                    request.getMatchNumber())) {

                throw new IllegalArgumentException(
                        "Match number is already used in this series");
            }

            boolean teamAInSeries = seriesTeamRepository
                    .existsBySeriesAndTeam(series, teamA);

            boolean teamBInSeries = seriesTeamRepository
                    .existsBySeriesAndTeam(series, teamB);

            if (!teamAInSeries || !teamBInSeries) {
                throw new IllegalArgumentException(
                        "Both match teams must belong to the series");
            }

        } else if (request.getMatchNumber() != null) {

            throw new IllegalArgumentException(
                    "Match number can only be used with a series");
        }

        Match match = new Match();

        match.setName(request.getName());
        match.setFormat(request.getFormat());
        match.setTotalOvers(request.getTotalOvers());
        match.setMaxPlayersPerTeam(request.getMaxPlayersPerTeam());
        match.setScheduledAt(request.getScheduledAt());
        match.setVenue(request.getVenue());
        match.setSeries(series);
        match.setMatchNumber(request.getMatchNumber());

        Match savedMatch = matchRepository.save(match);

        MatchTeam matchTeamA = new MatchTeam();
        matchTeamA.setMatch(savedMatch);
        matchTeamA.setTeam(teamA);
        matchTeamA.setSide(MatchTeamSide.TEAM_A);

        matchTeamRepository.save(matchTeamA);

        MatchTeam matchTeamB = new MatchTeam();
        matchTeamB.setMatch(savedMatch);
        matchTeamB.setTeam(teamB);
        matchTeamB.setSide(MatchTeamSide.TEAM_B);

        matchTeamRepository.save(matchTeamB);

        return savedMatch;
    }

   
    @Transactional
    public MatchResponse updateMatch(
                Long matchId,
                CreateMatchRequest request) {

        // Only allow editing before the match starts.
        Match match = getScheduledMatchForModification(matchId);

        if (Objects.equals(request.getTeamAId(), request.getTeamBId())) {
                throw new IllegalArgumentException(
                        "Team A and Team B must be different");
        }

        Team teamA = teamRepository.findById(request.getTeamAId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Team A not found"));

        Team teamB = teamRepository.findById(request.getTeamBId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Team B not found"));

        // Validate series.
        Series series = null;

        if (request.getSeriesId() != null) {

                series = seriesRepository.findById(request.getSeriesId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Series not found"));

                if (series.getStatus() == SeriesStatus.COMPLETED
                        || series.getStatus() == SeriesStatus.CANCELLED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot edit a match in a completed or cancelled series");
                }

                if (request.getMatchNumber() == null
                        || request.getMatchNumber() < 1
                        || request.getMatchNumber() > series.getTotalMatches()) {
                throw new IllegalArgumentException(
                        "Invalid match number for this series");
                }

                if (matchRepository.existsBySeriesAndMatchNumberAndIdNot(
                        series, request.getMatchNumber(), matchId)) {
                throw new IllegalArgumentException(
                        "Match number is already used in this series");
                }

                if (!seriesTeamRepository.existsBySeriesAndTeam(series, teamA)
                        || !seriesTeamRepository.existsBySeriesAndTeam(series, teamB)) {
                throw new IllegalArgumentException(
                        "Both match teams must belong to the series");
                }

        } else if (request.getMatchNumber() != null) {
                throw new IllegalArgumentException(
                        "Match number can only be used with a series");
        }

        // Find existing team associations.
        List<MatchTeam> existingTeams = matchTeamRepository.findByMatch(match);

        MatchTeam matchTeamA = existingTeams.stream()
                .filter(mt -> mt.getSide() == MatchTeamSide.TEAM_A)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Team A association is missing"));

        MatchTeam matchTeamB = existingTeams.stream()
                .filter(mt -> mt.getSide() == MatchTeamSide.TEAM_B)
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Team B association is missing"));

        boolean teamsChanged =
                !Objects.equals(matchTeamA.getTeam().getId(), teamA.getId())
                || !Objects.equals(matchTeamB.getTeam().getId(), teamB.getId());

        // Check whether this match belongs to a SeriesFixture.
        SeriesFixture fixture = seriesFixtureRepository.findByMatch(match)
                .map(found -> seriesFixtureRepository.findByIdForUpdate(
                        found.getId()).orElseThrow(() ->
                        new ResourceNotFoundException("Fixture not found")))
                .orElse(null);

        if (fixture != null) {

                Long currentSeriesId = match.getSeries() == null
                        ? null : match.getSeries().getId();

                // Fixture-controlled values cannot be independently changed.
                if (!Objects.equals(request.getSeriesId(), currentSeriesId)
                        || !Objects.equals(request.getMatchNumber(),
                                match.getMatchNumber())
                        || !Objects.equals(fixture.getSeries().getId(),
                                currentSeriesId)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Series and match number must be managed through the fixture.");
                }

                if (teamsChanged) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Teams for a fixture-managed match must be changed through Series Fixture management.");
                }

        } else if (teamsChanged
                && (matchLineupRepository.existsByMatch(match)
                || playingXIRepository.existsByMatch(match))) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot change teams after lineup or Playing XI preparation.");
        }

        // Update actual match.
        match.setName(request.getName());
        match.setFormat(request.getFormat());
        match.setTotalOvers(request.getTotalOvers());
        match.setMaxPlayersPerTeam(request.getMaxPlayersPerTeam());
        match.setScheduledAt(request.getScheduledAt());
        match.setVenue(request.getVenue());
        match.setSeries(series);
        match.setMatchNumber(request.getMatchNumber());

        matchRepository.save(match);

        // Update teams for standalone or manually created matches.
        // Delete and recreate to support swapping Team A and Team B.
        if (teamsChanged) {

                matchTeamRepository.deleteByMatch(match);
                matchTeamRepository.flush();

                MatchTeam newTeamA = new MatchTeam();
                newTeamA.setMatch(match);
                newTeamA.setTeam(teamA);
                newTeamA.setSide(MatchTeamSide.TEAM_A);

                MatchTeam newTeamB = new MatchTeam();
                newTeamB.setMatch(match);
                newTeamB.setTeam(teamB);
                newTeamB.setSide(MatchTeamSide.TEAM_B);

                matchTeamRepository.saveAll(List.of(newTeamA, newTeamB));
        }

        // Keep fixture metadata synchronized.
        if (fixture != null) {

                fixture.setName(request.getName());
                fixture.setFormat(request.getFormat());
                fixture.setTotalOvers(request.getTotalOvers());
                fixture.setMaxPlayersPerTeam(request.getMaxPlayersPerTeam());
                fixture.setScheduledAt(request.getScheduledAt());
                fixture.setVenue(request.getVenue());

                seriesFixtureRepository.save(fixture);
        }

        return toMatchResponse(match);
    }

    public java.util.List<MatchResponse> getAllMatches() {

        return matchRepository.findAll()
                .stream()
                .map(this::toMatchResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public java.util.List<MatchResponse> getMatchHistory() {

                return matchRepository.findMatchHistory()
                        .stream()
                        .map(this::toMatchResponse)
                        .toList();
    }

    private MatchResponse toMatchResponse(Match match) {

        MatchResponse response = new MatchResponse();

        response.setId(match.getId());
        response.setName(match.getName());
        response.setFormat(match.getFormat());
        response.setTotalOvers(match.getTotalOvers());
        response.setMaxPlayersPerTeam(match.getMaxPlayersPerTeam());
        response.setAbandonmentReason(
                match.getAbandonmentReason() == null
                        ? null
                        : match.getAbandonmentReason()
                                .replaceAll("(?i)\\bappropriate\\b", "inappropriate")
        );
        response.setAbandonedAt(match.getAbandonedAt());

        if (match.getSeries() != null) {
            response.setSeriesId(match.getSeries().getId());
            response.setSeriesName(match.getSeries().getName());
        }

        response.setMatchNumber(match.getMatchNumber());
        response.setScheduledAt(match.getScheduledAt());
        response.setVenue(match.getVenue());
        response.setStatus(match.getStatus());
        response.setCreatedAt(match.getCreatedAt());
        response.setManOfTheMatch(com.cricklocal.dto.PlayerAwardResponse.from(
                match.getManOfTheMatch(),
                match.getManOfTheMatchReason(),
                match.getManOfTheMatchFinalizedBy(),
                match.getManOfTheMatchFinalizedAt()));

        java.util.List<MatchTeamResponse> teams = matchTeamRepository
                .findByMatch(match)
                .stream()
                .map(this::toMatchTeamResponse)
                .toList();

        response.setTeams(teams);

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
    public MatchResponse getMatchById(Long matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Match not found"));

        return toMatchResponse(match);
    }

    @Transactional
    public MatchResponse abandonMatch(Long matchId, String reason) {

                Match match = matchRepository.findByIdForUpdate(matchId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Match not found"));

                if (match.getStatus() == MatchStatus.ABANDONED) {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "This match is already abandoned."
                        );
                }

                if (match.getStatus() == MatchStatus.COMPLETED
                        || match.getStatus() == MatchStatus.CANCELLED) {

                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Completed or cancelled matches cannot be abandoned."
                        );
                }

                String normalizedReason = reason == null ? "" : reason.trim();

                if (normalizedReason.length() < 10
                        || normalizedReason.length() > 1000) {
                        throw new IllegalArgumentException(
                                "The explanation must contain between 10 and 1000 characters."
                        );
                }

                match.setStatus(MatchStatus.ABANDONED);
                match.setAbandonmentReason(normalizedReason);
                match.setAbandonedAt(Instant.now());

                Match savedMatch = matchRepository.save(match);
                seriesStatusService.refreshForMatch(savedMatch);
                return toMatchResponse(savedMatch);
        }

        private Match getScheduledMatchForModification(Long matchId) {

                Match match = matchRepository.findByIdForUpdate(matchId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Match not found"));

                if (match.getStatus() != MatchStatus.SCHEDULED) {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Only matches that have not started can be edited or deleted."
                        );
                }

                return match;
    }

    
    @Transactional
    public void deleteMatch(Long matchId) {

        Match match = getScheduledMatchForModification(matchId);

        // Extra protection: do not delete if scoring deliveries exist,
        // even if the match status has not been updated correctly.
        Long deliveryCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM deliveries d " +
                "JOIN innings i ON i.id = d.innings_id " +
                "WHERE i.match_id = ?",
                Long.class,
                matchId
        );

        if (deliveryCount != null && deliveryCount > 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot delete a match that has started scoring."
                );
        }

        // Prevent deletion if another fixture depends on this match.
        Long dependentFixtures = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM series_fixture_participants " +
                "WHERE source_match_id = ?",
                Long.class,
                matchId
        );

        if (dependentFixtures != null && dependentFixtures > 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot delete this match because another fixture depends on it."
                );
        }

        // Delete innings children referencing deliveries.
        jdbcTemplate.update(
                "DELETE FROM fall_of_wickets WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        jdbcTemplate.update(
                "DELETE FROM fielding_events WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        jdbcTemplate.update(
                "DELETE FROM short_run_adjustments WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        // Delete deliveries.
        jdbcTemplate.update(
                "DELETE FROM deliveries WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        // Delete innings statistics and state.
        jdbcTemplate.update(
                "DELETE FROM batting_innings WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        jdbcTemplate.update(
                "DELETE FROM bowling_innings WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        jdbcTemplate.update(
                "DELETE FROM partnerships WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        jdbcTemplate.update(
                "DELETE FROM innings_states WHERE innings_id IN " +
                "(SELECT id FROM innings WHERE match_id = ?)", matchId);

        // Delete innings.
        jdbcTemplate.update(
                "DELETE FROM innings WHERE match_id = ?", matchId);

        // Delete MatchTeam entities through JPA so Hibernate
        // synchronizes the persistence context correctly.
        matchTeamRepository.deleteByMatch(match);
        matchTeamRepository.flush();

        // Delete remaining direct match dependencies.
        String[] tables = {
                "match_lineups",
                "playing_xis",
                "match_results",
                "tosses",
                "score_display_access",
                "score_operator_access",
                "score_operator_session"
        };

        for (String table : tables) {
                jdbcTemplate.update(
                        "DELETE FROM " + table + " WHERE match_id = ?",
                        matchId
                );
        }

        // Delete participants belonging to this match.
        jdbcTemplate.update(
                "DELETE FROM series_fixture_participants WHERE match_id = ?",
                matchId);

        // Preserve SeriesFixture and detach Match through JPA.
        // This synchronizes Hibernate's persistence context before Match deletion.
        seriesFixtureRepository.findByMatch(match).ifPresent(fixture -> {
                fixture.setMatch(null);
                seriesFixtureRepository.saveAndFlush(fixture);
        });

        // Finally delete Match.
        matchRepository.delete(match);
        matchRepository.flush();
    }
}