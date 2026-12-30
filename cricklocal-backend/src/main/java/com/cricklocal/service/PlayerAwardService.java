package com.cricklocal.service;

import com.cricklocal.dto.BattingInningsResponse;
import com.cricklocal.dto.BowlingInningsResponse;
import com.cricklocal.dto.FieldingEventResponse;
import com.cricklocal.dto.FinalizePlayerAwardRequest;
import com.cricklocal.dto.InningsScorecardResponse;
import com.cricklocal.dto.PlayerAwardCandidateResponse;
import com.cricklocal.dto.PlayerAwardResponse;
import com.cricklocal.dto.ScorecardResponse;
import com.cricklocal.entity.AwardPointRule;
import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchLineup;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.User;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.enums.WicketType;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.AwardPointRuleRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.SeriesRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PlayerAwardService {

    private final MatchRepository matchRepository;
    private final SeriesRepository seriesRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final PlayerRepository playerRepository;
    private final ScorecardService scorecardService;
    private final SeriesStatusService seriesStatusService;
    private final AuthenticationService authenticationService;
    private final AwardPointRuleRepository awardPointRuleRepository;

    public PlayerAwardService(
            MatchRepository matchRepository,
            SeriesRepository seriesRepository,
            MatchLineupRepository matchLineupRepository,
            PlayerRepository playerRepository,
            ScorecardService scorecardService,
            SeriesStatusService seriesStatusService,
            AuthenticationService authenticationService,
            AwardPointRuleRepository awardPointRuleRepository) {
        this.matchRepository = matchRepository;
        this.seriesRepository = seriesRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.playerRepository = playerRepository;
        this.scorecardService = scorecardService;
        this.seriesStatusService = seriesStatusService;
        this.authenticationService = authenticationService;
        this.awardPointRuleRepository = awardPointRuleRepository;
    }

    @Transactional
    public List<PlayerAwardCandidateResponse> getMatchCandidates(Long matchId) {
        Match match = findMatch(matchId);
        requireFinalMatch(match);
        return buildCandidates(List.of(match));
    }

    @Transactional
    public PlayerAwardResponse finalizeManOfTheMatch(
            Long matchId,
            FinalizePlayerAwardRequest request,
            Authentication authentication) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Match not found: " + matchId));
        requireFinalMatch(match);

        PlayerAwardCandidateResponse candidate = buildCandidates(List.of(match))
                .stream()
                .filter(item -> item.playerId().equals(request.getPlayerId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "The selected player did not participate in this match"));

        Player player = playerRepository.findById(candidate.playerId())
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
        User actor = requireCurrentUser(authentication);

        match.setManOfTheMatch(player);
        match.setManOfTheMatchReason(normalizeReason(request.getReason()));
        match.setManOfTheMatchFinalizedBy(actor);
        match.setManOfTheMatchFinalizedAt(Instant.now());

        Match saved = matchRepository.save(match);
        return PlayerAwardResponse.from(
                saved.getManOfTheMatch(),
                saved.getManOfTheMatchReason(),
                saved.getManOfTheMatchFinalizedBy(),
                saved.getManOfTheMatchFinalizedAt());
    }

    @Transactional
    public List<PlayerAwardCandidateResponse> getSeriesCandidates(
            Long seriesId,
            Set<Long> accessibleMatchIds) {
        Series series = findSeries(seriesId);
        seriesStatusService.refreshForSeries(series);
        requireCompletedSeries(series);
        return buildCandidates(completedMatches(series, accessibleMatchIds));
    }

    @Transactional
    public PlayerAwardResponse finalizeManOfTheSeries(
            Long seriesId,
            FinalizePlayerAwardRequest request,
            Authentication authentication,
            Set<Long> accessibleMatchIds) {
        Series series = seriesRepository.findByIdForUpdate(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found: " + seriesId));
        seriesStatusService.refreshForSeries(series);
        requireCompletedSeries(series);

        PlayerAwardCandidateResponse candidate = buildCandidates(completedMatches(series, accessibleMatchIds))
                .stream()
                .filter(item -> item.playerId().equals(request.getPlayerId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "The selected player did not participate in a completed match in this series"));

        Player player = playerRepository.findById(candidate.playerId())
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
        User actor = requireCurrentUser(authentication);

        series.setManOfTheSeries(player);
        series.setManOfTheSeriesReason(normalizeReason(request.getReason()));
        series.setManOfTheSeriesFinalizedBy(actor);
        series.setManOfTheSeriesFinalizedAt(Instant.now());

        Series saved = seriesRepository.save(series);
        return PlayerAwardResponse.from(
                saved.getManOfTheSeries(),
                saved.getManOfTheSeriesReason(),
                saved.getManOfTheSeriesFinalizedBy(),
                saved.getManOfTheSeriesFinalizedAt());
    }

    private List<PlayerAwardCandidateResponse> buildCandidates(List<Match> matches) {
        Map<String, BigDecimal> pointsPerUnit = awardPointRuleRepository
                .findAllByOrderBySortOrderAscIdAsc()
                .stream()
                .filter(rule -> Boolean.TRUE.equals(rule.getEnabled()))
                .collect(Collectors.toMap(
                        AwardPointRule::getRuleKey,
                        AwardPointRule::getPointsPerUnit,
                        (first, duplicate) -> first));

        Map<Long, AwardTotals> totalsByPlayer = new LinkedHashMap<>();

        for (Match match : matches) {
            for (MatchLineup lineup : matchLineupRepository.findByMatch(match)) {
                if (!Boolean.TRUE.equals(lineup.getPlaying())) {
                    continue;
                }
                Player player = lineup.getPlayer();
                totalsByPlayer.computeIfAbsent(
                        player.getId(),
                        ignored -> new AwardTotals(player.getId(), player.getDisplayName()));
            }

            ScorecardResponse scorecard = scorecardService.getScorecard(match.getId());
            for (InningsScorecardResponse innings : scorecard.getInnings()) {
                for (BattingInningsResponse batting : innings.getBatting()) {
                    AwardTotals totals = totalsByPlayer.get(batting.getPlayerId());
                    if (totals != null) {
                        totals.battingRuns += value(batting.getRuns());
                        totals.ballsFaced += value(batting.getBallsFaced());
                        totals.fours += value(batting.getFours());
                        totals.sixes += value(batting.getSixes());
                        totals.dotBalls += value(batting.getDots());
                    }
                }

                for (BowlingInningsResponse bowling : innings.getBowling()) {
                    AwardTotals totals = totalsByPlayer.get(bowling.getPlayerId());
                    if (totals != null) {
                        totals.wickets += value(bowling.getWickets());
                        totals.runsConceded += value(bowling.getRunsConceded());
                        totals.ballsBowled += value(bowling.getBallsBowled());
                        totals.maidens += value(bowling.getMaidens());
                        totals.foursConceded += value(bowling.getFoursConceded());
                        totals.sixesConceded += value(bowling.getSixesConceded());
                        totals.widesConceded += value(bowling.getWides());
                        totals.noBallsConceded += value(bowling.getNoBalls());
                    }
                }

                for (FieldingEventResponse event : innings.getFieldingEvents()) {
                    AwardTotals totals = totalsByPlayer.get(event.getFielderId());
                    if (totals == null || event.getWicketType() == null) {
                        continue;
                    }
                    WicketType wicketType = event.getWicketType();
                    if (wicketType == WicketType.CAUGHT) {
                        totals.catches++;
                    } else if (wicketType == WicketType.RUN_OUT) {
                        totals.runOuts++;
                    } else if (wicketType == WicketType.STUMPED) {
                        totals.stumpings++;
                    }
                }
            }
        }

        List<PlayerAwardCandidateResponse> candidates = new ArrayList<>();
        for (AwardTotals totals : totalsByPlayer.values()) {
            candidates.add(totals.toResponse(pointsPerUnit));
        }

        candidates.sort(
                Comparator.comparingDouble(PlayerAwardCandidateResponse::recommendationScore)
                        .reversed()
                        .thenComparing(
                                PlayerAwardCandidateResponse::battingRuns,
                                Comparator.reverseOrder())
                        .thenComparing(
                                PlayerAwardCandidateResponse::wickets,
                                Comparator.reverseOrder())
                        .thenComparing(PlayerAwardCandidateResponse::playerName,
                                String.CASE_INSENSITIVE_ORDER));
        return candidates;
    }

    private List<Match> completedMatches(
            Series series,
            Set<Long> accessibleMatchIds) {
        List<Match> completedMatches =
                matchRepository.findBySeriesOrderByMatchNumberAsc(series)
                        .stream()
                        .filter(match -> match.getStatus() == MatchStatus.COMPLETED)
                        .toList();

        if (accessibleMatchIds != null
                && completedMatches.stream().anyMatch(
                        match -> !accessibleMatchIds.contains(match.getId()))) {
            throw new AccessDeniedException(
                    "Man of the Series can only be finalised by an organiser "
                            + "with access to every completed match in the series");
        }

        return completedMatches;
    }

    private Match findMatch(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Match not found: " + matchId));
    }

    private Series findSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found: " + seriesId));
    }

    private void requireFinalMatch(Match match) {
        if (match.getStatus() != MatchStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "Man of the Match can only be finalised after the match is completed");
        }
    }

    private void requireCompletedSeries(Series series) {
        if (series.getStatus() != SeriesStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "Man of the Series can only be finalised after all series fixtures are completed");
        }
    }

    private User requireCurrentUser(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            throw new AccessDeniedException("An authenticated user is required");
        }
        return authenticationService.getUserForGoogleLogin(oauth2User);
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return null;
        }
        String normalized = reason.trim();
        if (normalized.length() > 500) {
            throw new IllegalArgumentException("Award reason cannot exceed 500 characters");
        }
        return normalized;
    }

    private int value(Integer number) {
        return number == null ? 0 : number;
    }

    private static BigDecimal contribution(
            Map<String, BigDecimal> pointsPerUnit,
            String ruleKey,
            int count) {
        BigDecimal points = pointsPerUnit.get(ruleKey);
        if (points == null || count == 0) {
            return BigDecimal.ZERO;
        }
        return points.multiply(BigDecimal.valueOf(count));
    }

    private static final class AwardTotals {
        private final Long playerId;
        private final String playerName;
        private int battingRuns;
        private int ballsFaced;
        private int fours;
        private int sixes;
        private int dotBalls;
        private int wickets;
        private int runsConceded;
        private int ballsBowled;
        private int maidens;
        private int catches;
        private int runOuts;
        private int stumpings;
        private int foursConceded;
        private int sixesConceded;
        private int widesConceded;
        private int noBallsConceded;

        private AwardTotals(Long playerId, String playerName) {
            this.playerId = playerId;
            this.playerName = playerName;
        }

        private PlayerAwardCandidateResponse toResponse(Map<String, BigDecimal> pointsPerUnit) {
            // This score is a configurable shortlist guide; an organiser still selects the award winner.
            BigDecimal score = BigDecimal.ZERO
                    .add(contribution(pointsPerUnit, "RUN_SCORED", battingRuns))
                    .add(contribution(pointsPerUnit, "WICKET_TAKEN", wickets))
                    .add(contribution(pointsPerUnit, "MAIDEN_OVER", maidens))
                    .add(contribution(pointsPerUnit, "CATCH", catches))
                    .add(contribution(pointsPerUnit, "RUN_OUT", runOuts))
                    .add(contribution(pointsPerUnit, "STUMPING", stumpings))
                    .add(contribution(pointsPerUnit, "RUN_CONCEDED", runsConceded))
                    .add(contribution(pointsPerUnit, "FOUR_BONUS", fours))
                    .add(contribution(pointsPerUnit, "SIX_BONUS", sixes))
                    .add(contribution(pointsPerUnit, "DOT_BALL", dotBalls))
                    .add(contribution(pointsPerUnit, "FOUR_CONCEDED", foursConceded))
                    .add(contribution(pointsPerUnit, "SIX_CONCEDED", sixesConceded))
                    .add(contribution(pointsPerUnit, "WIDE_CONCEDED", widesConceded))
                    .add(contribution(pointsPerUnit, "NO_BALL_CONCEDED", noBallsConceded));

            double recommendationScore = score.setScale(2, RoundingMode.HALF_UP).doubleValue();

            return new PlayerAwardCandidateResponse(
                    playerId,
                    playerName,
                    battingRuns,
                    ballsFaced,
                    fours,
                    sixes,
                    wickets,
                    runsConceded,
                    ballsBowled,
                    maidens,
                    catches,
                    runOuts,
                    stumpings,
                    recommendationScore);
        }
    }
}