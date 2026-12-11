package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.SeriesFixtureRepository;
import com.cricklocal.repository.SeriesRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

@Service
public class SeriesStatusService {

    private final SeriesRepository seriesRepository;
    private final MatchRepository matchRepository;
    private final SeriesFixtureRepository fixtureRepository;

    public SeriesStatusService(
            SeriesRepository seriesRepository,
            MatchRepository matchRepository,
            SeriesFixtureRepository fixtureRepository) {

        this.seriesRepository = seriesRepository;
        this.matchRepository = matchRepository;
        this.fixtureRepository = fixtureRepository;
    }

    @Transactional
    public void refreshForMatch(Match match) {
        if (match != null && match.getSeries() != null) {
            refreshForSeries(match.getSeries());
        }
    }

    @Transactional
    public void refreshAllSeriesStatuses() {
        seriesRepository.findAll().forEach(this::refreshForSeries);
    }

    @Transactional
    public void refreshForSeries(Series series) {

        if (series == null || series.getStatus() == SeriesStatus.CANCELLED) {
            return;
        }

        List<SeriesFixture> plannedFixtures =
                fixtureRepository.findBySeriesOrderByFixtureNumberAsc(series);

        SeriesStatus nextStatus;

        // Dynamic tournament: planned fixtures determine completion.
        if (!plannedFixtures.isEmpty()) {

            boolean allFixturesFinal = plannedFixtures.stream()
                    .allMatch(fixture -> {
                        Match match = fixture.getMatch();

                        return match != null
                                && isFinalStatus(match.getStatus());
                    });

            boolean anyMatchInProgress = plannedFixtures.stream()
                    .map(SeriesFixture::getMatch)
                    .filter(Objects::nonNull)
                    .anyMatch(match ->
                            match.getStatus() == MatchStatus.LIVE
                                    || isFinalStatus(match.getStatus()));

            if (allFixturesFinal) {
                nextStatus = SeriesStatus.COMPLETED;
            } else if (anyMatchInProgress) {
                nextStatus = SeriesStatus.LIVE;
            } else {
                nextStatus = SeriesStatus.PLANNED;
            }

        } else {

            // Legacy tournament: preserve totalMatches calculation.
            List<Match> fixtures =
                    matchRepository.findBySeriesOrderByMatchNumberAsc(series);

            int requiredMatches = series.getTotalMatches() == null
                    ? 0
                    : series.getTotalMatches();

            boolean allRequiredMatchesFinal =
                    requiredMatches > 0
                            && IntStream.rangeClosed(1, requiredMatches)
                                    .allMatch(matchNumber -> fixtures.stream()
                                            .filter(match -> Objects.equals(
                                                    match.getMatchNumber(),
                                                    matchNumber))
                                            .findFirst()
                                            .map(match ->
                                                    isFinalStatus(match.getStatus()))
                                            .orElse(false));

            if (allRequiredMatchesFinal) {
                nextStatus = SeriesStatus.COMPLETED;
            } else if (fixtures.stream()
                    .anyMatch(match ->
                            match.getStatus() == MatchStatus.LIVE
                                    || isFinalStatus(match.getStatus()))) {
                nextStatus = SeriesStatus.LIVE;
            } else {
                nextStatus = SeriesStatus.PLANNED;
            }
        }

        if (series.getStatus() != nextStatus) {
            series.setStatus(nextStatus);
            seriesRepository.save(series);
        }
    }

    private boolean isFinalStatus(MatchStatus status) {
        return status == MatchStatus.COMPLETED
                || status == MatchStatus.ABANDONED;
    }
}