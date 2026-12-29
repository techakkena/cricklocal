package com.cricklocal.service;

import com.cricklocal.dto.PublicSeriesSearchResultResponse;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesPublicAccess;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.SeriesPublicAccessRepository;
import com.cricklocal.repository.SeriesRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SeriesPublicAccessServiceTest {

    @Test
    void searchesPublishedSeriesAndMapsMatchingMatchInformation() {
        SeriesPublicAccessRepository accessRepository = mock(SeriesPublicAccessRepository.class);
        SeriesRepository seriesRepository = mock(SeriesRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);

        Series series = mock(Series.class);
        when(series.getId()).thenReturn(15L);
        when(series.getName()).thenReturn("Summer Cup");
        when(series.getStatus()).thenReturn(SeriesStatus.LIVE);
        when(series.getStartDate()).thenReturn(LocalDate.of(2026, 12, 1));
        when(series.getEndDate()).thenReturn(LocalDate.of(2026, 12, 31));

        Match match = mock(Match.class);
        when(match.getId()).thenReturn(42L);
        when(match.getName()).thenReturn("Summer Cup Final");
        when(match.getMatchNumber()).thenReturn(5);
        when(match.getStatus()).thenReturn(MatchStatus.SCHEDULED);
        when(match.getScheduledAt()).thenReturn(Instant.parse("2026-12-30T10:00:00Z"));
        when(match.getVenue()).thenReturn("Community Ground");

        SeriesPublicAccess access = mock(SeriesPublicAccess.class);
        when(access.getSeries()).thenReturn(series);
        when(access.getAccessToken()).thenReturn("published-token");
        when(accessRepository.searchActivePublishedSeries("final", PageRequest.of(0, 30)))
                .thenReturn(List.of(access));
        when(matchRepository.findBySeriesOrderByMatchNumberAsc(series))
                .thenReturn(List.of(match));

        SeriesPublicAccessService service = new SeriesPublicAccessService(
                accessRepository, seriesRepository, matchRepository);
        List<PublicSeriesSearchResultResponse> results = service.searchPublishedSeries(" Final ");

        assertEquals(1, results.size());
        assertEquals(15L, results.get(0).seriesId());
        assertEquals("Summer Cup", results.get(0).seriesName());
        assertEquals("published-token", results.get(0).accessToken());
        assertEquals(1, results.get(0).matchingMatches().size());
        assertEquals(42L, results.get(0).matchingMatches().get(0).matchId());
        assertEquals("Summer Cup Final", results.get(0).matchingMatches().get(0).matchName());
        verify(accessRepository).searchActivePublishedSeries("final", PageRequest.of(0, 30));
    }

    @Test
    void returnsNoResultsForQueriesShorterThanTwoCharacters() {
        SeriesPublicAccessRepository accessRepository = mock(SeriesPublicAccessRepository.class);
        SeriesRepository seriesRepository = mock(SeriesRepository.class);
        MatchRepository matchRepository = mock(MatchRepository.class);

        SeriesPublicAccessService service = new SeriesPublicAccessService(
                accessRepository, seriesRepository, matchRepository);

        assertTrue(service.searchPublishedSeries(" ").isEmpty());
        assertTrue(service.searchPublishedSeries("A").isEmpty());
        verifyNoInteractions(accessRepository, matchRepository);
    }
}