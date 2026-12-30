package com.cricklocal.service;

import com.cricklocal.dto.BattingInningsResponse;
import com.cricklocal.dto.BowlingInningsResponse;
import com.cricklocal.dto.FieldingEventResponse;
import com.cricklocal.dto.InningsScorecardResponse;
import com.cricklocal.dto.PlayerAwardCandidateResponse;
import com.cricklocal.dto.ScorecardResponse;
import com.cricklocal.entity.AwardPointRule;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchLineup;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Series;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.enums.WicketType;
import com.cricklocal.repository.AwardPointRuleRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.SeriesRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerAwardServiceTest {

    @Mock
    private MatchRepository matchRepository;
    @Mock
    private SeriesRepository seriesRepository;
    @Mock
    private MatchLineupRepository matchLineupRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private ScorecardService scorecardService;
    @Mock
    private SeriesStatusService seriesStatusService;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private AwardPointRuleRepository awardPointRuleRepository;

    @InjectMocks
    private PlayerAwardService playerAwardService;

    @Test
    void matchCandidatesAreLimitedToPlayingLineupAndRankedByConfiguredCombinedPerformance() {
        Match match = mock(Match.class);
        when(match.getId()).thenReturn(42L);
        when(match.getStatus()).thenReturn(MatchStatus.COMPLETED);
        when(matchRepository.findById(42L)).thenReturn(Optional.of(match));

        Player batter = player(1L, "Top Batter");
        Player allRounder = player(2L, "All Rounder");

        MatchLineup batterLineup = lineup(batter, true);
        MatchLineup allRounderLineup = lineup(allRounder, true);
        MatchLineup substituteLineup = mock(MatchLineup.class);
        when(substituteLineup.getPlaying()).thenReturn(false);
        when(matchLineupRepository.findByMatch(match)).thenReturn(List.of(
                batterLineup,
                allRounderLineup,
                substituteLineup));

        BattingInningsResponse batterLine = new BattingInningsResponse();
        batterLine.setPlayerId(1L);
        batterLine.setRuns(50);

        BattingInningsResponse allRounderLine = new BattingInningsResponse();
        allRounderLine.setPlayerId(2L);
        allRounderLine.setRuns(20);

        BowlingInningsResponse allRounderBowling = new BowlingInningsResponse();
        allRounderBowling.setPlayerId(2L);
        allRounderBowling.setWickets(2);
        allRounderBowling.setRunsConceded(10);

        FieldingEventResponse catchEvent = new FieldingEventResponse();
        catchEvent.setFielderId(2L);
        catchEvent.setWicketType(WicketType.CAUGHT);

        InningsScorecardResponse innings = new InningsScorecardResponse();
        innings.setBatting(List.of(batterLine, allRounderLine));
        innings.setBowling(List.of(allRounderBowling));
        innings.setFieldingEvents(List.of(catchEvent));

        ScorecardResponse scorecard = new ScorecardResponse();
        scorecard.setInnings(List.of(innings));
        when(scorecardService.getScorecard(42L)).thenReturn(scorecard);
        when(awardPointRuleRepository.findAllByOrderBySortOrderAscIdAsc())
                .thenReturn(List.of(
                        rule("RUN_SCORED", "1.00", true, true),
                        rule("WICKET_TAKEN", "20.00", true, true),
                        rule("MAIDEN_OVER", "8.00", true, true),
                        rule("CATCH", "8.00", true, true),
                        rule("RUN_OUT", "10.00", true, true),
                        rule("STUMPING", "10.00", true, true),
                        rule("RUN_CONCEDED", "-0.25", true, true)));

        List<PlayerAwardCandidateResponse> candidates =
                playerAwardService.getMatchCandidates(42L);

        assertEquals(2, candidates.size());
        assertEquals("All Rounder", candidates.get(0).playerName());
        assertEquals(20, candidates.get(0).battingRuns());
        assertEquals(2, candidates.get(0).wickets());
        assertEquals(1, candidates.get(0).catches());
        assertEquals(65.5, candidates.get(0).recommendationScore(), 0.001);
        assertEquals("Top Batter", candidates.get(1).playerName());
        assertEquals(50.0, candidates.get(1).recommendationScore(), 0.001);
        verify(scorecardService).getScorecard(42L);
    }

    @Test
    void matchAwardCandidatesAreUnavailableUntilMatchIsFinal() {
        Match match = mock(Match.class);
        when(match.getStatus()).thenReturn(MatchStatus.LIVE);
        when(matchRepository.findById(42L)).thenReturn(Optional.of(match));

        assertThrows(IllegalArgumentException.class,
                () -> playerAwardService.getMatchCandidates(42L));

        verifyNoInteractions(matchLineupRepository, scorecardService, awardPointRuleRepository);
    }

    @Test
    void seriesCandidatesRequireAccessToEveryCompletedMatch() {
        Series series = mock(Series.class);
        when(series.getStatus()).thenReturn(SeriesStatus.COMPLETED);
        when(seriesRepository.findById(7L)).thenReturn(Optional.of(series));

        Match accessibleMatch = mock(Match.class);
        when(accessibleMatch.getId()).thenReturn(70L);
        when(accessibleMatch.getStatus()).thenReturn(MatchStatus.COMPLETED);

        Match hiddenMatch = mock(Match.class);
        when(hiddenMatch.getId()).thenReturn(71L);
        when(hiddenMatch.getStatus()).thenReturn(MatchStatus.COMPLETED);

        when(matchRepository.findBySeriesOrderByMatchNumberAsc(series))
                .thenReturn(List.of(accessibleMatch, hiddenMatch));

        assertThrows(
                AccessDeniedException.class,
                () -> playerAwardService.getSeriesCandidates(7L, Set.of(70L)));

        verifyNoInteractions(matchLineupRepository, scorecardService, awardPointRuleRepository);
    }

    private AwardPointRule rule(String key, String points, boolean enabled, boolean mandatory) {
        AwardPointRule rule = new AwardPointRule();
        rule.setRuleKey(key);
        rule.setPointsPerUnit(new BigDecimal(points));
        rule.setEnabled(enabled);
        rule.setMandatory(mandatory);
        return rule;
    }

    private Player player(Long id, String name) {
        Player player = mock(Player.class);
        when(player.getId()).thenReturn(id);
        when(player.getDisplayName()).thenReturn(name);
        return player;
    }

    private MatchLineup lineup(Player player, boolean playing) {
        MatchLineup lineup = mock(MatchLineup.class);
        when(lineup.getPlayer()).thenReturn(player);
        when(lineup.getPlaying()).thenReturn(playing);
        return lineup;
    }
}