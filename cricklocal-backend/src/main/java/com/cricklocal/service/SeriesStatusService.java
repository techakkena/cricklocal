package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.Series;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.repository.MatchRepository;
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

    public SeriesStatusService(
            SeriesRepository seriesRepository,
            MatchRepository matchRepository) {
        this.seriesRepository = seriesRepository;
        this.matchRepository = matchRepository;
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
                                                match.getMatchNumber(), matchNumber))
                                        .findFirst()
                                        .map(match ->
                                                match.getStatus() == MatchStatus.COMPLETED
                                                        || match.getStatus() == MatchStatus.ABANDONED)
                                        .orElse(false));

        SeriesStatus nextStatus;

        if (allRequiredMatchesFinal) {
            nextStatus = SeriesStatus.COMPLETED;
        } else if (fixtures.stream()
                .anyMatch(match ->
                        match.getStatus() == MatchStatus.LIVE
                                || match.getStatus() == MatchStatus.COMPLETED
                                || match.getStatus() == MatchStatus.ABANDONED)) {
            // A series remains in progress after its first final match
            // until every configured fixture has a final outcome.
            nextStatus = SeriesStatus.LIVE;
        } else {
            nextStatus = SeriesStatus.PLANNED;
        }

        if (series.getStatus() != nextStatus) {
            series.setStatus(nextStatus);
            seriesRepository.save(series);
        }
    }
}
