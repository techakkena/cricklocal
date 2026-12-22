package com.cricklocal.service;

import com.cricklocal.dto.DeliveryResponse;
import com.cricklocal.dto.RecordDeliveryRequest;
import com.cricklocal.entity.BattingInnings;
import com.cricklocal.entity.BowlingInnings;
import com.cricklocal.entity.Delivery;
import com.cricklocal.entity.FieldingEvent;
import com.cricklocal.entity.Innings;
import com.cricklocal.entity.InningsState;
import com.cricklocal.entity.MatchLineup;
import com.cricklocal.entity.Partnership;
import com.cricklocal.entity.Player;
import com.cricklocal.entity.ShortRunAdjustment;
import com.cricklocal.enums.DeliveryResult;
import com.cricklocal.enums.DismissalEnd;
import com.cricklocal.enums.ExtraType;
import com.cricklocal.enums.InningsStatus;
import com.cricklocal.enums.WicketType;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.DeliveryRepository;
import com.cricklocal.repository.InningsRepository;
import com.cricklocal.repository.InningsStateRepository;
import com.cricklocal.repository.MatchLineupRepository;
import com.cricklocal.repository.PlayerRepository;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.MatchResultRepository;
import com.cricklocal.repository.FieldingEventRepository;
import com.cricklocal.repository.FallOfWicketRepository;
import com.cricklocal.repository.ShortRunAdjustmentRepository;
import com.cricklocal.entity.Match;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.MatchFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import com.cricklocal.dto.RecordMatchResultRequest;
import com.cricklocal.enums.MatchResultType;
import java.util.List;
import java.util.Optional;
import java.util.HashSet;
import java.util.Set;

@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final MatchLineupRepository matchLineupRepository;
    private final InningsStateRepository inningsStateRepository;
    private final BattingInningsService battingInningsService;
    private final BowlingInningsService bowlingInningsService;
    private final FieldingEventRepository fieldingEventRepository;
    private final PartnershipService partnershipService;
    private final FallOfWicketService fallOfWicketService;
    private final MatchResultService matchResultService;
    private final FallOfWicketRepository fallOfWicketRepository;
    private final MatchResultRepository matchResultRepository;
    private final MatchRepository matchRepository;
    private final ShortRunAdjustmentRepository shortRunAdjustmentRepository;


    public DeliveryService(
                DeliveryRepository deliveryRepository,
                InningsRepository inningsRepository,
                PlayerRepository playerRepository,
                MatchLineupRepository matchLineupRepository,
                InningsStateRepository inningsStateRepository,
                BattingInningsService battingInningsService,
                BowlingInningsService bowlingInningsService,
                FieldingEventRepository fieldingEventRepository,
                PartnershipService partnershipService,
                FallOfWicketService fallOfWicketService,
                MatchResultService matchResultService,
                FallOfWicketRepository fallOfWicketRepository,
                MatchResultRepository matchResultRepository,
                MatchRepository matchRepository,
                ShortRunAdjustmentRepository shortRunAdjustmentRepository) {

        this.deliveryRepository = deliveryRepository;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.matchLineupRepository = matchLineupRepository;
        this.inningsStateRepository = inningsStateRepository;
        this.battingInningsService = battingInningsService;
        this.bowlingInningsService = bowlingInningsService;
        this.fieldingEventRepository = fieldingEventRepository;
        this.partnershipService = partnershipService;
        this.fallOfWicketService = fallOfWicketService;
        this.matchResultService = matchResultService;
        this.fallOfWicketRepository = fallOfWicketRepository;
        this.matchResultRepository = matchResultRepository;
        this.matchRepository = matchRepository;
        this.shortRunAdjustmentRepository = shortRunAdjustmentRepository;
    }

    /**
     * Record a temporary retirement due to injury without creating a Delivery.
     * The replacement enters at the retiring batter's end; the over, ball
     * count, score, wicket count and bowler statistics remain unchanged.
     */
    @Transactional
    public void retireHurt(
            Long inningsId,
            Long retiredPlayerId,
            Long replacementPlayerId) {

        Innings initialInnings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException("Innings not found"));

        Match lockedMatch = matchRepository.findByIdForUpdate(
                        initialInnings.getMatch().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));

        if (lockedMatch.getStatus() == MatchStatus.COMPLETED
                || lockedMatch.getStatus() == MatchStatus.ABANDONED
                || lockedMatch.getStatus() == MatchStatus.CANCELLED) {
            throw new IllegalStateException(
                    "Cannot change retired batter status for a completed, abandoned, or cancelled match");
        }

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException("Innings not found"));

        if (innings.getStatus() != InningsStatus.LIVE) {
            throw new IllegalArgumentException("Innings is not live");
        }

        if (retiredPlayerId == null || replacementPlayerId == null) {
            throw new IllegalArgumentException(
                    "Retiring batter and replacement batter are required");
        }

        if (retiredPlayerId.equals(replacementPlayerId)) {
            throw new IllegalArgumentException(
                    "The replacement batter must be different from the retiring batter");
        }

        InningsState state = inningsStateRepository
                .findByInnings(innings)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Innings state not found"));

        Player retiredPlayer = playerRepository.findById(retiredPlayerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Retiring batter not found"));

        Player replacementPlayer = playerRepository.findById(replacementPlayerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Replacement batter not found"));

        boolean retiringStriker =
                state.getStriker() != null
                        && state.getStriker().getId().equals(retiredPlayerId);
        boolean retiringNonStriker =
                state.getNonStriker() != null
                        && state.getNonStriker().getId().equals(retiredPlayerId);

        if (!retiringStriker && !retiringNonStriker) {
            throw new IllegalArgumentException(
                    "Only the current striker or non-striker can retire hurt");
        }

        Player otherCurrentBatter =
                retiringStriker ? state.getNonStriker() : state.getStriker();

        if (otherCurrentBatter != null
                && otherCurrentBatter.getId().equals(replacementPlayerId)) {
            throw new IllegalArgumentException(
                    "Replacement batter is already at the crease");
        }

        MatchLineup retiredLineup = matchLineupRepository
                .findByMatchAndPlayer(innings.getMatch(), retiredPlayer)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Retiring batter is not in the match lineup"));

        MatchLineup replacementLineup = matchLineupRepository
                .findByMatchAndPlayer(innings.getMatch(), replacementPlayer)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Replacement batter is not in the match lineup"));

        if (!retiredLineup.getTeam().getId()
                .equals(innings.getBattingTeam().getId())
                || !Boolean.TRUE.equals(retiredLineup.getPlaying())) {
            throw new IllegalArgumentException(
                    "Retiring batter must be in the batting team's playing XI");
        }

        if (!replacementLineup.getTeam().getId()
                .equals(innings.getBattingTeam().getId())
                || !Boolean.TRUE.equals(replacementLineup.getPlaying())) {
            throw new IllegalArgumentException(
                    "Replacement batter must be in the batting team's playing XI");
        }

        Set<Long> appearedPlayerIds = new HashSet<>();
        for (Delivery delivery :
                deliveryRepository.findByInningsOrderByDeliveryNumberAsc(innings)) {
            if (delivery.getBatter() != null) {
                appearedPlayerIds.add(delivery.getBatter().getId());
            }
            if (delivery.getNonStriker() != null) {
                appearedPlayerIds.add(delivery.getNonStriker().getId());
            }
        }

        for (BattingInnings battingInnings :
                battingInningsService.getByInnings(innings)) {
            if (hasBattingParticipation(battingInnings)) {
                appearedPlayerIds.add(battingInnings.getPlayer().getId());
            }
        }

        if (state.getStriker() != null) {
            appearedPlayerIds.add(state.getStriker().getId());
        }
        if (state.getNonStriker() != null) {
            appearedPlayerIds.add(state.getNonStriker().getId());
        }

        Set<Long> activeRetiredHurtPlayerIds =
                getActiveRetiredHurtPlayerIds(innings);

        boolean replacementPreviouslyBatted =
                appearedPlayerIds.contains(replacementPlayerId);
        boolean replacementCanReturn =
                activeRetiredHurtPlayerIds.contains(replacementPlayerId);

        if (replacementPreviouslyBatted && !replacementCanReturn) {
            throw new IllegalArgumentException(
                    "A previous batter can return only if they are retired hurt");
        }

        if (!replacementPreviouslyBatted
                && innings.getMatch().getFormat() == MatchFormat.CUSTOM
                && appearedPlayerIds.size()
                        >= innings.getMatch().getMaxPlayersPerTeam()) {
            throw new IllegalArgumentException(
                    "Maximum batting participants ("
                            + innings.getMatch().getMaxPlayersPerTeam()
                            + ") have already been used");
        }

        BattingInnings retiredBatting = battingInningsService.getOrCreate(
                innings,
                retiredPlayer);

        if (Boolean.TRUE.equals(retiredBatting.getDismissed())) {
            throw new IllegalArgumentException(
                    "A dismissed batter cannot retire hurt");
        }

        retiredBatting.setDismissed(false);
        retiredBatting.setDismissalType(WicketType.RETIRED_HURT.name());
        retiredBatting.setDismissedByPlayer(null);
        battingInningsService.save(retiredBatting);

        // Reuse an existing batting row when a retired-hurt batter returns,
        // preserving their runs, balls faced, boundaries and batting position.
        BattingInnings replacementBatting = battingInningsService.getOrCreate(
                innings,
                replacementPlayer);

        if (Boolean.TRUE.equals(replacementBatting.getDismissed())) {
            throw new IllegalArgumentException(
                    "A dismissed batter cannot return to the crease");
        }

        if (WicketType.RETIRED_HURT.name()
                .equals(replacementBatting.getDismissalType())) {
            replacementBatting.setDismissalType(null);
            replacementBatting.setDismissed(false);
            replacementBatting.setDismissedByPlayer(null);
            battingInningsService.save(replacementBatting);
        }

        // Replace the batter at the same end. No delivery is saved and no
        // runs, wickets, balls, overs, bowler figures or strike rotation change.
        if (retiringStriker) {
            state.setStriker(replacementPlayer);
        } else {
            state.setNonStriker(replacementPlayer);
        }
        inningsStateRepository.save(state);

        // A different pair is now at the crease, so start a fresh partnership
        // segment without treating the retirement as a wicket.
        Partnership activePartnership =
                partnershipService.getActivePartnership(innings);
        if (activePartnership != null) {
            activePartnership.setActive(false);
            partnershipService.save(activePartnership);
        }
        initializePartnershipIfNeeded(innings);
    }

    private Set<Long> getActiveRetiredHurtPlayerIds(Innings innings) {
        Set<Long> activeRetiredHurtPlayerIds = new HashSet<>();

        for (Delivery delivery :
                deliveryRepository.findByInningsOrderByDeliveryNumberAsc(innings)) {
            boolean retiredHurtEvent =
                    Boolean.TRUE.equals(delivery.getWicket())
                            && delivery.getWicketType() == WicketType.RETIRED_HURT;

            // A player appearing in a later delivery has returned to bat.
            // Do not clear the status on the legacy retirement event itself.
            if (!retiredHurtEvent) {
                if (delivery.getBatter() != null) {
                    activeRetiredHurtPlayerIds.remove(
                            delivery.getBatter().getId());
                }
                if (delivery.getNonStriker() != null) {
                    activeRetiredHurtPlayerIds.remove(
                            delivery.getNonStriker().getId());
                }
            }

            if (retiredHurtEvent && delivery.getDismissedPlayer() != null) {
                activeRetiredHurtPlayerIds.add(
                        delivery.getDismissedPlayer().getId());
            } else if (Boolean.TRUE.equals(delivery.getWicket())
                    && delivery.getDismissedPlayer() != null) {
                activeRetiredHurtPlayerIds.remove(
                        delivery.getDismissedPlayer().getId());
            }
        }

        // New retired-hurt entries are stored on the batter's scorecard row,
        // not in delivery history.
        for (BattingInnings battingInnings :
                battingInningsService.getByInnings(innings)) {
            if (!Boolean.TRUE.equals(battingInnings.getDismissed())
                    && WicketType.RETIRED_HURT.name()
                            .equals(battingInnings.getDismissalType())) {
                activeRetiredHurtPlayerIds.add(
                        battingInnings.getPlayer().getId());
            }
        }

        // A batter occupying either end has already returned. This also
        // handles legacy RETIRED_HURT delivery rows whose return happened
        // through a wicket replacement before the next ball was faced.
        InningsState state = inningsStateRepository
                .findByInnings(innings)
                .orElse(null);
        if (state != null) {
            if (state.getStriker() != null) {
                activeRetiredHurtPlayerIds.remove(
                        state.getStriker().getId());
            }
            if (state.getNonStriker() != null) {
                activeRetiredHurtPlayerIds.remove(
                        state.getNonStriker().getId());
            }
        }

        return activeRetiredHurtPlayerIds;
    }

    @Transactional
    public DeliveryResponse recordDelivery(
                        Long inningsId,
                        RecordDeliveryRequest request) {

                // Retirement hurt changes batter status only; it is never a delivery.
                if (request != null
                        && Boolean.TRUE.equals(request.getWicket())
                        && request.getWicketType() == WicketType.RETIRED_HURT) {
                        throw new IllegalArgumentException(
                                "Retired hurt must be recorded as a batter status change, not as a delivery");
                }

                // 1. Find innings
                 Innings initialInnings = inningsRepository.findById(inningsId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Innings not found"));

                Match lockedMatch = matchRepository.findByIdForUpdate(
                                initialInnings.getMatch().getId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Match not found"));

                if (lockedMatch.getStatus() == MatchStatus.COMPLETED
                                || lockedMatch.getStatus() == MatchStatus.ABANDONED
                                || lockedMatch.getStatus() == MatchStatus.CANCELLED) {

                        throw new IllegalStateException(
                                "Cannot record deliveries for a completed, abandoned, or cancelled match");
                }

                Innings innings = inningsRepository.findById(inningsId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException("Innings not found"));

                // Innings must be live
                if (innings.getStatus() != InningsStatus.LIVE) {
                        throw new IllegalArgumentException(
                                "Innings is not live");
                }

                // 3. Find batter
                Player batter = playerRepository.findById(
                                request.getBatterId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Batter not found"));

                Player nonStriker = playerRepository.findById(
                                request.getNonStrikerId())
                                .orElseThrow(() ->
                                        new ResourceNotFoundException(
                                                "Non-striker not found"));


                // 4. Find bowler
                Player bowler = playerRepository.findById(
                                request.getBowlerId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Bowler not found"));

                // 5. Find current innings state
                InningsState state = inningsStateRepository
                        .findByInnings(innings)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Innings state not found"));

                // 6. Batter must be the current striker
                if (state.getStriker() == null
                        || !state.getStriker().getId()
                        .equals(batter.getId())) {

                        throw new IllegalArgumentException(
                                "Batter is not the current striker");
                }

                // 7. Batter and non-striker must be different
                if (batter.getId().equals(nonStriker.getId())) {
                        throw new IllegalArgumentException(
                                "Batter and non-striker must be different players");
                }

                // 8. Non-striker must be the current non-striker
                if (state.getNonStriker() == null
                        || !state.getNonStriker().getId()
                        .equals(nonStriker.getId())) {

                        throw new IllegalArgumentException(
                                "Non-striker is not the current non-striker");
                }

                // 9. Bowler must be the current bowler
                if (state.getCurrentBowler() == null
                        || !state.getCurrentBowler().getId()
                        .equals(bowler.getId())) {

                        throw new IllegalArgumentException(
                                "Bowler is not the current bowler");
                }

                // 10. Batter and bowler must be different
                if (batter.getId().equals(bowler.getId())) {
                        throw new IllegalArgumentException(
                                "Batter and bowler must be different players");
                }

                // 11. Verify batter is in the match lineup
                MatchLineup batterLineup =
                        matchLineupRepository
                                .findByMatchAndPlayer(
                                        innings.getMatch(),
                                        batter)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "Batter is not in the match lineup"));

                // 12. Verify non-striker is in the match lineup
                MatchLineup nonStrikerLineup =
                                matchLineupRepository
                                        .findByMatchAndPlayer(
                                                innings.getMatch(),
                                                nonStriker)
                                        .orElseThrow(() ->
                                                new IllegalArgumentException(
                                                        "Non-striker is not in the match lineup"));

                        // Non-striker must belong to batting team
                        if (!nonStrikerLineup.getTeam().getId()
                                .equals(innings.getBattingTeam().getId())) {

                        throw new IllegalArgumentException(
                                "Non-striker does not belong to the batting team");
                }

                // Non-striker must be playing
                if (!nonStrikerLineup.getPlaying()) {
                throw new IllegalArgumentException(
                        "Non-striker is not in the playing XI");
                }


                // 13. Verify bowler is in the match lineup
                MatchLineup bowlerLineup =
                        matchLineupRepository
                                .findByMatchAndPlayer(
                                        innings.getMatch(),
                                        bowler)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "Bowler is not in the match lineup"));

                // 14. Batter must belong to batting team
                if (!batterLineup.getTeam().getId()
                        .equals(innings.getBattingTeam().getId())) {

                        throw new IllegalArgumentException(
                                "Batter does not belong to the batting team");
                }

                // 15. Bowler must belong to bowling team
                if (!bowlerLineup.getTeam().getId()
                        .equals(innings.getBowlingTeam().getId())) {

                        throw new IllegalArgumentException(
                                "Bowler does not belong to the bowling team");
                }

                // 16. Batter must be playing
                if (!batterLineup.getPlaying()) {
                        throw new IllegalArgumentException(
                                "Batter is not in the playing XI");
                }

                // 17. Bowler must be playing
                if (!bowlerLineup.getPlaying()) {
                        throw new IllegalArgumentException(
                                "Bowler is not in the playing XI");
                }

                // 18. Validate extra runs
                validateExtras(request);

                // 18. Validate wicket information
                validateWicket(request, innings);

                // 19. Calculate delivery values
                boolean legalDelivery =
                        request.getExtraType() != ExtraType.WIDE
                                && request.getExtraType() != ExtraType.NO_BALL;

                int totalRuns =
                        request.getRunsOffBat()
                                + request.getExtraRuns();

                DeliveryResult result =
                        determineDeliveryResult(request);

                // 20. Calculate delivery position
                int deliveryNumber =
                        (int) deliveryRepository.countByInnings(innings) + 1;

                int legalBallsBefore =
                        innings.getLegalBalls();

                int maximumLegalBalls =
                        innings.getMatch().getTotalOvers() * 6;

                if (legalBallsBefore >= maximumLegalBalls) {
                throw new IllegalArgumentException(
                        "Maximum overs for this innings have been completed");
                }

                int overNumber =
                        (legalBallsBefore / 6) + 1;

                int ballInOver =
                        (legalBallsBefore % 6) + 1;

                // 21. Create delivery
                Delivery delivery = new Delivery();

                delivery.setInnings(innings);
                delivery.setBatter(batter);
                delivery.setNonStriker(nonStriker);
                delivery.setBowler(bowler);

                delivery.setDeliveryNumber(deliveryNumber);
                delivery.setOverNumber(overNumber);
                delivery.setBallInOver(ballInOver);

                delivery.setLegalDelivery(legalDelivery);

                delivery.setRunsOffBat(
                        request.getRunsOffBat());

                delivery.setExtraRuns(
                        request.getExtraRuns());

                delivery.setTotalRuns(totalRuns);

                delivery.setExtraType(
                        request.getExtraType());

                delivery.setResult(result);

                delivery.setWicket(
                        request.getWicket());

                delivery.setWicketType(
                        request.getWicketType());

                delivery.setDismissalEnd(
                        request.getDismissalEnd());

                // 20. Set dismissed player
                Player dismissedPlayer = null;

                if (request.getDismissedPlayerId() != null) {

                        dismissedPlayer =
                                playerRepository.findById(
                                        request.getDismissedPlayerId())
                                        .orElseThrow(() ->
                                                new ResourceNotFoundException(
                                                        "Dismissed player not found"));

                        delivery.setDismissedPlayer(
                                dismissedPlayer);
                }

                // 21. Set fielder
                if (request.getFielderId() != null) {

                        Player fielder =
                                playerRepository.findById(
                                        request.getFielderId())
                                        .orElseThrow(() ->
                                                new ResourceNotFoundException(
                                                        "Fielder not found"));

                        delivery.setFielder(fielder);
                }

                initializePartnershipIfNeeded(innings);

                // 22. Save delivery
                Delivery savedDelivery =
                        deliveryRepository.save(delivery);

                updatePartnership(innings, savedDelivery);

                // 23. Update innings score
                innings.setTotalRuns(
                        innings.getTotalRuns()
                                + savedDelivery.getTotalRuns());

                if (savedDelivery.getLegalDelivery()) {

                        innings.setLegalBalls(
                                innings.getLegalBalls() + 1);
                }

                if (innings.getLegalBalls() >= maximumLegalBalls) {

                        innings.setStatus(InningsStatus.COMPLETED);
                        innings.setCompletedAt(Instant.now());
                }

                if (Boolean.TRUE.equals(savedDelivery.getWicket())
                        && savedDelivery.getWicketType()
                                != WicketType.RETIRED_HURT) {

                        innings.setWickets(
                                innings.getWickets() + 1);

                        int battingPlayerLimit;

                        if (innings.getMatch().getFormat() == MatchFormat.CUSTOM) {

                                battingPlayerLimit =
                                        innings.getMatch().getMaxPlayersPerTeam();

                        } else {

                                battingPlayerLimit = (int) matchLineupRepository
                                        .findByMatchAndTeam(
                                                innings.getMatch(),
                                                innings.getBattingTeam())
                                        .stream()
                                        .filter(lineup ->
                                                Boolean.TRUE.equals(lineup.getPlaying()))
                                        .count();
                        }

                        if (innings.getWickets() >= battingPlayerLimit - 1) {
                                innings.setStatus(InningsStatus.COMPLETED);
                                innings.setCompletedAt(Instant.now());
                        }
                }

                // Check target completion for innings 2
                if (innings.getInningsNumber() == 2) {

                        Innings firstInnings =
                                inningsRepository
                                        .findByMatchAndInningsNumber(
                                                innings.getMatch(),
                                                1)
                                        .orElseThrow(() ->
                                                new IllegalArgumentException(
                                                        "Innings 1 not found for innings 2"));

                        int target =
                                firstInnings.getTotalRuns() + 1;

                        if (innings.getTotalRuns() >= target) {

                                innings.setStatus(InningsStatus.COMPLETED);
                                innings.setCompletedAt(Instant.now());
                        }
                }

                inningsRepository.save(innings);

                // Match result is saved only after operator confirmation.

                createFallOfWicket(innings, savedDelivery);

                // 24. Update batting statistics
                updateBattingStatistics(
                        innings,
                        savedDelivery);

                updateBowlingStatistics(innings, savedDelivery);

                createFieldingEvent(savedDelivery);

                // 25. Find new batter
                Player newBatter = null;

                if (Boolean.TRUE.equals(
                        savedDelivery.getWicket())
                        && request.getNewBatterId() != null) {

                        newBatter =
                                playerRepository.findById(
                                        request.getNewBatterId())
                                        .orElseThrow(() ->
                                                new ResourceNotFoundException(
                                                        "New batter not found"));

                        // A retired-hurt batter may return on a later wicket.
                        // Clear only their temporary status; preserve their score.
                        BattingInnings returningBatting =
                                battingInningsService.getOrCreate(
                                        innings,
                                        newBatter);

                        if (!Boolean.TRUE.equals(returningBatting.getDismissed())
                                && WicketType.RETIRED_HURT.name()
                                        .equals(returningBatting.getDismissalType())) {
                                returningBatting.setDismissalType(null);
                                returningBatting.setDismissed(false);
                                returningBatting.setDismissedByPlayer(null);
                                battingInningsService.save(returningBatting);
                        }
                }

                // 25. Update innings state
                updateInningsStateAfterDelivery(
                        state,
                        savedDelivery,
                        newBatter);

                if (Boolean.TRUE.equals(savedDelivery.getWicket())
                        && newBatter != null) {

                        initializePartnershipIfNeeded(innings);
                }

                // 26. Build response
                return toDeliveryResponse(
                        savedDelivery,
                        innings);
    }


    @Transactional(readOnly = true)
    public java.util.List<DeliveryResponse> getDeliveries(
                Long inningsId) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Innings not found"));

        return deliveryRepository
                .findByInningsOrderByDeliveryNumberAsc(innings)
                .stream()
                .map(delivery ->
                        toDeliveryResponse(delivery, innings))
                .toList();
   }

   
    @Transactional
    public void undoLastDelivery(Long inningsId) {

        Innings initialInnings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Innings not found"));

        Match lockedMatch = matchRepository.findByIdForUpdate(
                        initialInnings.getMatch().getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Match not found"));

        if (lockedMatch.getStatus() == MatchStatus.COMPLETED
                        || lockedMatch.getStatus() == MatchStatus.ABANDONED
                        || lockedMatch.getStatus() == MatchStatus.CANCELLED) {

                throw new IllegalStateException(
                        "Cannot undo deliveries for a completed, abandoned, or cancelled match");
        }

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Innings not found"));

        Optional<Delivery> lastDeliveryOptional =
        deliveryRepository.findTopByInningsOrderByDeliveryNumberDesc(innings);

        if (lastDeliveryOptional.isEmpty()) {
                throw new IllegalStateException(
                        "There are no deliveries to undo");
        }

        Delivery lastDelivery = lastDeliveryOptional.get();

        // Reverse deductions associated with the delivery being undone.
        // Keep the adjustment records for audit history.
        
        List<ShortRunAdjustment> linkedAdjustments =
                shortRunAdjustmentRepository
                        .findByDeliveryAndReversedFalse(lastDelivery);

        for (ShortRunAdjustment adjustment : linkedAdjustments) {
        adjustment.setReversed(true);

        // Clear the foreign-key reference before deleting the delivery.
        adjustment.setDelivery(null);
        }

        shortRunAdjustmentRepository.saveAll(linkedAdjustments);

        // Ensure the adjustment updates reach the database before delivery deletion.
        shortRunAdjustmentRepository.flush();

        // Calculate runs from all deliveries except the one being undone.
        List<Delivery> remainingDeliveries =
                deliveryRepository
                        .findByInningsOrderByDeliveryNumberAsc(innings)
                        .stream()
                        .filter(delivery ->
                                !delivery.getId().equals(lastDelivery.getId()))
                        .toList();

        int remainingDeliveryRuns = remainingDeliveries.stream()
                .mapToInt(delivery ->
                        delivery.getTotalRuns() == null
                                ? 0
                                : delivery.getTotalRuns())
                .sum();

        int activeDeductions =
                shortRunAdjustmentRepository
                        .sumRunsDeductedByInnings(innings);

        int updatedTotal = remainingDeliveryRuns - activeDeductions;

        if (updatedTotal < 0) {
                throw new IllegalStateException(
                        "Cannot undo this delivery because the remaining score "
                                + "would be negative after Short Runs deductions.");
        }

        innings.setTotalRuns(updatedTotal);

        // Undo legal ball count.
        if (Boolean.TRUE.equals(lastDelivery.getLegalDelivery())) {
                innings.setLegalBalls(
                        Math.max(0, innings.getLegalBalls() - 1));
        }

        // Undo wicket count, excluding retired hurt.
        if (Boolean.TRUE.equals(lastDelivery.getWicket())
                && lastDelivery.getWicketType() != WicketType.RETIRED_HURT) {
                innings.setWickets(
                        Math.max(0, innings.getWickets() - 1));
        }

        innings.setStatus(InningsStatus.LIVE);
        innings.setCompletedAt(null);

        // Remove a persisted result if undoing the second innings.
        if (innings.getInningsNumber() == 2) {
                Match match = innings.getMatch();

                matchResultRepository.findByMatch(match)
                        .ifPresent(matchResult -> {
                        matchResultRepository.delete(matchResult);
                        match.setStatus(MatchStatus.LIVE);
                        matchRepository.save(match);
                        });
        }

        // Reverse player, partnership, innings and bowling statistics.
        undoBattingStatistics(innings, lastDelivery);
        undoPartnership(innings, lastDelivery);

        // If this was the first and only delivery, return the innings
        // to its pre-initialization state.
        // Always restore the state saved before the delivery,
        // including when undoing the first and only delivery.
        undoInningsState(innings, lastDelivery);

        undoBowlingStatistics(innings, lastDelivery);

        // Remove events associated with the delivery.
        fallOfWicketRepository.deleteByDelivery(lastDelivery);
        fieldingEventRepository.deleteByDelivery(lastDelivery);

        deliveryRepository.delete(lastDelivery);
        inningsRepository.save(innings);
   }

   private void undoBattingStatistics(
                        Innings innings,
                        Delivery delivery) {

                BattingInnings battingInnings =
                        battingInningsService.getOrCreate(
                                innings,
                                delivery.getBatter());

                battingInnings.setRuns(
                        Math.max(
                                0,
                                battingInnings.getRuns()
                                        - delivery.getRunsOffBat()));

                if (delivery.getLegalDelivery()
                        && delivery.getExtraType() == ExtraType.NONE) {

                        battingInnings.setBallsFaced(
                                Math.max(
                                        0,
                                        battingInnings.getBallsFaced() - 1));
                }

                if (delivery.getRunsOffBat() == 4) {
                        battingInnings.setFours(
                                Math.max(
                                        0,
                                        battingInnings.getFours() - 1));
                }

                if (delivery.getRunsOffBat() == 6) {
                        battingInnings.setSixes(
                                Math.max(
                                        0,
                                        battingInnings.getSixes() - 1));
                }

                if (delivery.getLegalDelivery()
                        && delivery.getExtraType() == ExtraType.NONE
                        && delivery.getRunsOffBat() == 0) {

                        battingInnings.setDots(
                                Math.max(
                                        0,
                                        battingInnings.getDots() - 1));
                }

                if (delivery.getExtraType() != ExtraType.NONE
                        && delivery.getExtraType() != ExtraType.BYE
                        && delivery.getExtraType() != ExtraType.LEG_BYE) {

                        battingInnings.setExtrasFaced(
                                Math.max(
                                        0,
                                        battingInnings.getExtrasFaced()
                                                - delivery.getExtraRuns()));
                }

                if (Boolean.TRUE.equals(delivery.getWicket())
                        && delivery.getWicketType() != WicketType.RETIRED_HURT
                        && delivery.getDismissedPlayer() != null) {

                        BattingInnings dismissedBattingInnings =
                                battingInningsService.getOrCreate(
                                        innings,
                                        delivery.getDismissedPlayer());

                        dismissedBattingInnings.setDismissed(false);
                        dismissedBattingInnings.setDismissalType(null);
                        dismissedBattingInnings.setDismissedByPlayer(null);

                        battingInningsService.save(
                                dismissedBattingInnings);
                }

                battingInningsService.save(battingInnings);
   }

   private void undoBowlingStatistics(
                        Innings innings,
                        Delivery delivery) {

                BowlingInnings bowlingInnings =
                        bowlingInningsService.getOrCreate(
                                innings,
                                delivery.getBowler());

                int runsConceded =
                        delivery.getRunsOffBat();

                // Byes and leg-byes are not charged to the bowler.
                if (delivery.getExtraType() != ExtraType.BYE
                        && delivery.getExtraType() != ExtraType.LEG_BYE) {

                        runsConceded += delivery.getExtraRuns();
                }

                bowlingInnings.setRunsConceded(
                        Math.max(
                                0,
                                bowlingInnings.getRunsConceded()
                                        - runsConceded));

                // Only legal deliveries count as balls bowled.
                if (delivery.getLegalDelivery()) {

                        bowlingInnings.setBallsBowled(
                                Math.max(
                                        0,
                                        bowlingInnings.getBallsBowled() - 1));
                }

                if (delivery.getRunsOffBat() == 4) {

                        bowlingInnings.setFoursConceded(
                                Math.max(
                                        0,
                                        bowlingInnings.getFoursConceded() - 1));
                }

                if (delivery.getRunsOffBat() == 6) {

                        bowlingInnings.setSixesConceded(
                                Math.max(
                                        0,
                                        bowlingInnings.getSixesConceded() - 1));
                }

                if (delivery.getExtraType() == ExtraType.WIDE) {

                        bowlingInnings.setWides(
                                Math.max(
                                        0,
                                        bowlingInnings.getWides()
                                                - delivery.getExtraRuns()));
                }

                if (delivery.getExtraType() == ExtraType.NO_BALL) {

                        bowlingInnings.setNoBalls(
                                Math.max(
                                        0,
                                        bowlingInnings.getNoBalls() - 1));
                }

                if (Boolean.TRUE.equals(delivery.getWicket())) {

                        WicketType wicketType =
                                delivery.getWicketType();

                        if (wicketType == WicketType.BOWLED
                                || wicketType == WicketType.CAUGHT
                                || wicketType == WicketType.LBW
                                || wicketType == WicketType.STUMPED
                                || wicketType == WicketType.HIT_WICKET) {

                        bowlingInnings.setWickets(
                                Math.max(
                                        0,
                                        bowlingInnings.getWickets() - 1));
                        }
                }

                bowlingInningsService.save(bowlingInnings);
   }

   private void undoInningsState(
                Innings innings,
                Delivery delivery) {

        InningsState state =
                inningsStateRepository
                        .findByInnings(innings)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Innings state not found"));

        /*
        * A Delivery stores the striker, non-striker and bowler
        * that were in position BEFORE this delivery was recorded.
        *
        * Therefore undo should restore those exact players instead
        * of trying to reverse rotations manually.
        */
        state.setStriker(
                delivery.getBatter());

        state.setNonStriker(
                delivery.getNonStriker());

        state.setCurrentBowler(
                delivery.getBowler());

        /*
        * Restore the exact over and legal-ball position that existed
        * before this delivery.
        *
        * ballInOver is 1-based:
        *
        *   1.1 -> 0 legal balls before delivery
        *   1.2 -> 1 legal ball before delivery
        *   ...
        *   1.6 -> 5 legal balls before delivery
        *
        * This also works for illegal deliveries because ballInOver
        * is calculated from the legal-ball count.
        */
        state.setCurrentOver(
                delivery.getOverNumber());

        state.setLegalBallsInOver(
                Math.max(
                        0,
                        delivery.getBallInOver() - 1));

        inningsStateRepository.save(state);
   }

   private void validateExtras(
            RecordDeliveryRequest request) {

        ExtraType extraType = request.getExtraType();
        Integer extraRuns = request.getExtraRuns();

        if (extraType == ExtraType.NONE && extraRuns != 0) {
            throw new IllegalArgumentException(
                    "Extra runs must be 0 when extra type is NONE");
        }

        if (extraType != ExtraType.NONE && extraRuns < 1) {
            throw new IllegalArgumentException(
                    "Extra runs must be at least 1 for an extra delivery");
        }
    }

    /**
     * A batting row can be created for an incoming batter before they face
     * a ball. When that wicket is undone, the empty row may remain in the
     * scorecard. Do not treat such a row as a participant for lineup limits.
     * Retired-hurt rows are included even when all batting figures are zero.
     */
    private boolean hasBattingParticipation(BattingInnings battingInnings) {
        return (battingInnings.getRuns() != null && battingInnings.getRuns() > 0)
                || (battingInnings.getBallsFaced() != null
                        && battingInnings.getBallsFaced() > 0)
                || (battingInnings.getFours() != null
                        && battingInnings.getFours() > 0)
                || (battingInnings.getSixes() != null
                        && battingInnings.getSixes() > 0)
                || (battingInnings.getDots() != null
                        && battingInnings.getDots() > 0)
                || (battingInnings.getExtrasFaced() != null
                        && battingInnings.getExtrasFaced() > 0)
                || Boolean.TRUE.equals(battingInnings.getDismissed())
                || battingInnings.getDismissalType() != null;
    }

    private void validateWicket(
                RecordDeliveryRequest request,
                Innings innings) {

        // --------------------------------------------------
        // No wicket
        // --------------------------------------------------
        if (!Boolean.TRUE.equals(request.getWicket())) {

                if (request.getWicketType() != null) {
                throw new IllegalArgumentException(
                        "Wicket type cannot be provided when there is no wicket");
                }

                if (request.getDismissedPlayerId() != null) {
                throw new IllegalArgumentException(
                        "Dismissed player cannot be provided when there is no wicket");
                }

                if (request.getNewBatterId() != null) {
                throw new IllegalArgumentException(
                        "New batter cannot be provided when there is no wicket");
                }

                if (request.getDismissalEnd() != null) {
                throw new IllegalArgumentException(
                        "Dismissal end cannot be provided when there is no wicket");
                }

                if (request.getFielderId() != null) {
                throw new IllegalArgumentException(
                        "Fielder cannot be provided when there is no wicket");
                }

                return;
        }

        // --------------------------------------------------
        // Wicket is present
        // --------------------------------------------------

        if (request.getWicketType() == null) {
                throw new IllegalArgumentException(
                        "Wicket type is required when there is a wicket");
        }

        if (request.getDismissedPlayerId() == null) {
                throw new IllegalArgumentException(
                        "Dismissed player is required when there is a wicket");
        }

        if (request.getNewBatterId() == null) {

        int battingPlayerLimit;

        if (innings.getMatch().getFormat() == MatchFormat.CUSTOM) {

                battingPlayerLimit =
                        innings.getMatch().getMaxPlayersPerTeam();

                // Retired Hurt does not count as a wicket,
                // but a replacement batter must enter.
                if (request.getWicketType() == WicketType.RETIRED_HURT) {
                throw new IllegalArgumentException(
                        "New batter is required when a player retires hurt");
                }

                // Retired Out and other dismissals count as wickets.
                int wicketsAfterThisDelivery = innings.getWickets() + 1;

                if (wicketsAfterThisDelivery < battingPlayerLimit - 1) {
                throw new IllegalArgumentException(
                        "New batter is required when there is a wicket");
                }

        } else {

                // Preserve existing behavior for other match formats.
                battingPlayerLimit = (int) matchLineupRepository
                        .findByMatchAndTeam(
                                innings.getMatch(),
                                innings.getBattingTeam())
                        .stream()
                        .filter(lineup ->
                                Boolean.TRUE.equals(lineup.getPlaying()))
                        .count();

                if (innings.getWickets() + 1 < battingPlayerLimit - 1) {
                throw new IllegalArgumentException(
                        "New batter is required when there is a wicket");
                }
        }
        }

        // RUN_OUT can happen at either end, so the end
        // must be explicitly supplied.
        if (request.getWicketType() == WicketType.RUN_OUT
                && request.getDismissalEnd() == null) {

                throw new IllegalArgumentException(
                        "Dismissal end is required for a run-out");
        }

        // All other dismissal types are striker dismissals.
        if (request.getWicketType() != WicketType.RUN_OUT
                && request.getDismissalEnd() == null) {

                request.setDismissalEnd(
                        DismissalEnd.STRIKER);
        }

        // --------------------------------------------------
        // Find dismissed player
        // --------------------------------------------------

        Player dismissedPlayer =
                playerRepository.findById(
                        request.getDismissedPlayerId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Dismissed player not found"));

        // --------------------------------------------------
        // Validate dismissed player's lineup
        // --------------------------------------------------

        MatchLineup dismissedPlayerLineup =
                matchLineupRepository
                        .findByMatchAndPlayer(
                                innings.getMatch(),
                                dismissedPlayer)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Dismissed player is not in the match lineup"));

        if (!dismissedPlayerLineup.getTeam().getId()
                .equals(innings.getBattingTeam().getId())) {

                throw new IllegalArgumentException(
                        "Dismissed player does not belong to the batting team");
        }

        if (!dismissedPlayerLineup.getPlaying()) {
                throw new IllegalArgumentException(
                        "Dismissed player is not in the playing XI");
        }

        // Custom Match: do not allow a new batter
        // when this dismissal ends the innings.
        if (innings.getMatch().getFormat() == MatchFormat.CUSTOM
                && request.getNewBatterId() != null
                && request.getWicketType() != WicketType.RETIRED_HURT) {

                int battingPlayerLimit =
                        innings.getMatch().getMaxPlayersPerTeam();

                if (innings.getWickets() + 1 >= battingPlayerLimit - 1) {
                        throw new IllegalArgumentException(
                                "Cannot select a new batter when the innings is ending");
                }
        }

        // --------------------------------------------------
        // Find and validate new batter
        // --------------------------------------------------

        Player newBatter = null;

        if (request.getNewBatterId() != null) {

                newBatter =
                        playerRepository.findById(
                                request.getNewBatterId())
                                .orElseThrow(() ->
                                        new ResourceNotFoundException(
                                                "New batter not found"));

                if (newBatter.getId().equals(
                        dismissedPlayer.getId())) {

                        throw new IllegalArgumentException(
                                "New batter cannot be the dismissed player");
                }

                // --------------------------------------------------
                // Validate new batter lineup
                // --------------------------------------------------

                MatchLineup newBatterLineup =
                        matchLineupRepository
                                .findByMatchAndPlayer(
                                        innings.getMatch(),
                                        newBatter)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "New batter is not in the match lineup"));

                if (!newBatterLineup.getTeam().getId()
                        .equals(innings.getBattingTeam().getId())) {

                        throw new IllegalArgumentException(
                                "New batter does not belong to the batting team");
                }

                if (!newBatterLineup.getPlaying()) {

                        throw new IllegalArgumentException(
                                "New batter is not in the playing XI");
                }
        }

        // --------------------------------------------------
        // Get current innings state
        // --------------------------------------------------

        InningsState state =
                inningsStateRepository
                        .findByInnings(innings)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Innings state not found"));

        // --------------------------------------------------
        // Validate dismissal end
        // --------------------------------------------------
        //
        // For a RUN_OUT, the dismissed player and the end where
        // the wicket was broken are independent.
        //
        // Examples:
        //   Striker       -> Striker End
        //   Striker       -> Non-Striker End
        //   Non-Striker   -> Striker End
        //   Non-Striker   -> Non-Striker End
        //
        // Do NOT require the dismissed player's current role
        // to match the dismissal end.

        if (request.getDismissalEnd() == null) {
        throw new IllegalArgumentException(
                "Dismissal end is required for a wicket");
        }

        // --------------------------------------------------
        // New batter cannot already occupy either end
        // --------------------------------------------------

        if (newBatter != null
                && state.getStriker() != null
                && state.getStriker().getId()
                .equals(newBatter.getId())) {
                throw new IllegalArgumentException(
                        "New batter is already the current striker");
        }

        // --------------------------------------------------
        // Custom Match: enforce distinct batting participants
        // --------------------------------------------------

        if (innings.getMatch().getFormat() == MatchFormat.CUSTOM
                && newBatter != null) {

        Set<Long> battingParticipantIds = new HashSet<>();
        Set<Long> dismissedPlayerIds = new HashSet<>();

        // Read previous delivery history.
        deliveryRepository
                .findByInningsOrderByDeliveryNumberAsc(innings)
                .forEach(delivery -> {
                    if (delivery.getBatter() != null) {
                        battingParticipantIds.add(delivery.getBatter().getId());
                    }

                    if (delivery.getNonStriker() != null) {
                        battingParticipantIds.add(delivery.getNonStriker().getId());
                    }

                    if (Boolean.TRUE.equals(delivery.getWicket())
                            && delivery.getWicketType() != WicketType.RETIRED_HURT
                            && delivery.getDismissedPlayer() != null) {
                        dismissedPlayerIds.add(
                                delivery.getDismissedPlayer().getId());
                    }
                });

        // Retired-hurt status is now stored on the batting row for new events.
        // The helper also reconstructs any still-active legacy delivery events.
        Set<Long> retiredHurtPlayerIds =
                getActiveRetiredHurtPlayerIds(innings);

        for (BattingInnings battingInnings :
                battingInningsService.getByInnings(innings)) {
            // An empty, non-dismissed row can be left behind when a wicket
            // is undone. It is not a participant until the batter has
            // recorded batting activity or a retirement/dismissal status.
            if (!hasBattingParticipation(battingInnings)) {
                continue;
            }

            Long playerId = battingInnings.getPlayer().getId();
            battingParticipantIds.add(playerId);

            if (Boolean.TRUE.equals(battingInnings.getDismissed())) {
                dismissedPlayerIds.add(playerId);
            }
        }

        // Include current batters.
        if (state.getStriker() != null) {
                battingParticipantIds.add(state.getStriker().getId());
        }

        if (state.getNonStriker() != null) {
                battingParticipantIds.add(state.getNonStriker().getId());
        }

        // Include the player being dismissed or retiring.
        battingParticipantIds.add(dismissedPlayer.getId());

        Long newBatterId = newBatter.getId();

        boolean hasPreviouslyParticipated =
                battingParticipantIds.contains(newBatterId);

        // A previously participating player can return only
        // if they retired hurt and were not subsequently dismissed.
        if (hasPreviouslyParticipated) {

                boolean canReturnAfterRetiredHurt =
                        retiredHurtPlayerIds.contains(newBatterId)
                                && !dismissedPlayerIds.contains(newBatterId);

                if (!canReturnAfterRetiredHurt) {
                throw new IllegalArgumentException(
                        "Only a player who retired hurt can return to bat");
                }

        } else {

                // A new participant consumes one batting place.
                if (battingParticipantIds.size()
                        >= innings.getMatch().getMaxPlayersPerTeam()) {

                throw new IllegalArgumentException(
                        "Maximum batting participants ("
                                + innings.getMatch().getMaxPlayersPerTeam()
                                + ") have already been used");
                }
        }
        }

        if (newBatter != null
                && state.getNonStriker() != null
                && state.getNonStriker().getId()
                .equals(newBatter.getId())) {
                throw new IllegalArgumentException(
                        "New batter is already the current non-striker");
        }

        // --------------------------------------------------
        // Validate fielder
        // --------------------------------------------------

        if (request.getFielderId() != null) {

                Player fielder =
                        playerRepository.findById(
                                request.getFielderId())
                                .orElseThrow(() ->
                                        new ResourceNotFoundException(
                                                "Fielder not found"));

                MatchLineup fielderLineup =
                        matchLineupRepository
                                .findByMatchAndPlayer(
                                        innings.getMatch(),
                                        fielder)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "Fielder is not in the match lineup"));

                if (!fielderLineup.getTeam().getId()
                        .equals(innings.getBowlingTeam().getId())) {

                throw new IllegalArgumentException(
                        "Fielder must belong to the bowling team");
                }

                if (!fielderLineup.getPlaying()) {
                throw new IllegalArgumentException(
                        "Fielder is not in the playing XI");
                }
        }
    }

    private DeliveryResult determineDeliveryResult(
            RecordDeliveryRequest request) {

        if (Boolean.TRUE.equals(request.getWicket())) {
            return DeliveryResult.WICKET;
        }

        if (request.getExtraType() != ExtraType.NONE) {
            return DeliveryResult.EXTRA;
        }

        if (request.getRunsOffBat() == 0) {
            return DeliveryResult.DOT_BALL;
        }

        if (request.getRunsOffBat() == 4) {
            return DeliveryResult.FOUR;
        }

        if (request.getRunsOffBat() == 6) {
            return DeliveryResult.SIX;
        }

        return DeliveryResult.RUNS;
    }

    private void updateBattingStatistics(
                Innings innings,
                Delivery delivery) {

        BattingInnings battingInnings =
                battingInningsService.getOrCreate(
                        innings,
                        delivery.getBatter());

        int runs = delivery.getRunsOffBat();

        battingInnings.setRuns(
                battingInnings.getRuns() + runs);

        // A batter faces a ball only when it is a legal delivery.
        if (delivery.getLegalDelivery()
                && delivery.getExtraType() == ExtraType.NONE) {

                battingInnings.setBallsFaced(
                        battingInnings.getBallsFaced() + 1);
        }

        if (runs == 4) {
                battingInnings.setFours(
                        battingInnings.getFours() + 1);
        }

        if (runs == 6) {
                battingInnings.setSixes(
                        battingInnings.getSixes() + 1);
        }

        if (delivery.getLegalDelivery()
                && delivery.getExtraType() == ExtraType.NONE
                && runs == 0) {

                battingInnings.setDots(
                        battingInnings.getDots() + 1);
        }

        // Retired Hurt is not a dismissal.
        // Record dismissal against the actual dismissed player.
        // This supports run-outs at either end.
        if (Boolean.TRUE.equals(delivery.getWicket())
                && delivery.getWicketType() != WicketType.RETIRED_HURT
                && delivery.getDismissedPlayer() != null) {

        BattingInnings dismissedBattingInnings =
                delivery.getDismissedPlayer().getId()
                        .equals(battingInnings.getPlayer().getId())
                        ? battingInnings
                        : battingInningsService.getOrCreate(
                                innings,
                                delivery.getDismissedPlayer());

        dismissedBattingInnings.setDismissed(true);

        if (delivery.getWicketType() != null) {
                dismissedBattingInnings.setDismissalType(
                        delivery.getWicketType().name());
        }

        dismissedBattingInnings.setDismissedByPlayer(
                delivery.getFielder());

        battingInningsService.save(dismissedBattingInnings);
        }

        battingInningsService.save(battingInnings);
    }

    private void updateBowlingStatistics(
                        Innings innings,
                        Delivery delivery) {

                BowlingInnings bowlingInnings =
                        bowlingInningsService.getOrCreate(
                                innings,
                                delivery.getBowler());

                int runsConceded = delivery.getRunsOffBat();

                // Byes and leg-byes are not charged to the bowler.
                if (delivery.getExtraType() != ExtraType.BYE
                        && delivery.getExtraType() != ExtraType.LEG_BYE) {

                        runsConceded += delivery.getExtraRuns();
                }

                bowlingInnings.setRunsConceded(
                        bowlingInnings.getRunsConceded() + runsConceded);

                // Only legal deliveries count as balls bowled.
                if (delivery.getLegalDelivery()) {

                        int ballsBowled =
                                bowlingInnings.getBallsBowled() + 1;

                        bowlingInnings.setBallsBowled(ballsBowled);

                        bowlingInnings.setOvers(ballsBowled / 6);
                }

                if (delivery.getRunsOffBat() == 4) {

                        bowlingInnings.setFoursConceded(
                                bowlingInnings.getFoursConceded() + 1);
                }

                if (delivery.getRunsOffBat() == 6) {

                        bowlingInnings.setSixesConceded(
                                bowlingInnings.getSixesConceded() + 1);
                }

                if (delivery.getExtraType() == ExtraType.WIDE) {

                        bowlingInnings.setWides(
                                bowlingInnings.getWides() + delivery.getExtraRuns());
                }

                if (delivery.getExtraType() == ExtraType.NO_BALL) {

                        bowlingInnings.setNoBalls(
                                bowlingInnings.getNoBalls() + 1);
                }

                if (Boolean.TRUE.equals(delivery.getWicket())) {

                        WicketType wicketType =
                                delivery.getWicketType();

                        // These dismissals are credited to the bowler.
                        if (wicketType == WicketType.BOWLED
                                || wicketType == WicketType.CAUGHT
                                || wicketType == WicketType.LBW
                                || wicketType == WicketType.STUMPED
                                || wicketType == WicketType.HIT_WICKET) {

                        bowlingInnings.setWickets(
                                bowlingInnings.getWickets() + 1);
                        }
                }

                bowlingInningsService.save(bowlingInnings);
    }

    private DeliveryResponse toDeliveryResponse(
            Delivery delivery,
            Innings innings) {

        DeliveryResponse response = new DeliveryResponse();

        response.setId(delivery.getId());

        response.setInningsId(
                innings.getId());

        response.setInningsNumber(
                innings.getInningsNumber());

        response.setDeliveryNumber(
                delivery.getDeliveryNumber());

        response.setOverNumber(
                delivery.getOverNumber());

        response.setBallInOver(
                delivery.getBallInOver());

        response.setBatterId(
                delivery.getBatter().getId());

        response.setBatterName(
                delivery.getBatter().getDisplayName());

        if (delivery.getNonStriker() != null) {
                response.setNonStrikerId(delivery.getNonStriker().getId());
                response.setNonStrikerName(
                        delivery.getNonStriker().getDisplayName());
        }

        response.setBowlerId(
                delivery.getBowler().getId());

        response.setBowlerName(
                delivery.getBowler().getDisplayName());

        response.setLegalDelivery(
                delivery.getLegalDelivery());

        response.setRunsOffBat(
                delivery.getRunsOffBat());

        response.setExtraRuns(
                delivery.getExtraRuns());

        response.setTotalRuns(
                delivery.getTotalRuns());

        response.setExtraType(
                delivery.getExtraType());

        response.setResult(
                delivery.getResult());

        response.setWicket(
                delivery.getWicket());

        response.setWicketType(
                delivery.getWicketType());

        response.setDismissalEnd(delivery.getDismissalEnd());

        if (delivery.getDismissedPlayer() != null) {

            response.setDismissedPlayerId(
                    delivery.getDismissedPlayer().getId());

            response.setDismissedPlayerName(
                    delivery.getDismissedPlayer().getDisplayName());
        }

        if (delivery.getFielder() != null) {

            response.setFielderId(
                    delivery.getFielder().getId());

            response.setFielderName(
                    delivery.getFielder().getDisplayName());
        }

        response.setInningsTotalRuns(
                innings.getTotalRuns());

        response.setInningsWickets(
                innings.getWickets());

        response.setInningsLegalBalls(
                innings.getLegalBalls());

        response.setCreatedAt(
                delivery.getCreatedAt());

        return response;
    }


    private void updateInningsStateAfterDelivery(
                InningsState state,
                Delivery delivery,
                Player newBatter) {

        boolean isWicket =
                Boolean.TRUE.equals(delivery.getWicket());

        boolean finalWicketWithoutReplacement =
        isWicket
                && newBatter == null
                && delivery.getDismissalEnd() != null;


        Player dismissedPlayer = delivery.getDismissedPlayer();
        DismissalEnd dismissalEnd = delivery.getDismissalEnd();

        // Handle wicket dismissal and replacement at the correct end.
        if (isWicket && dismissedPlayer != null && dismissalEnd != null) {

                boolean dismissedIsStriker =
                        state.getStriker() != null
                                && state.getStriker().getId()
                                        .equals(dismissedPlayer.getId());

                boolean dismissedIsNonStriker =
                        state.getNonStriker() != null
                                && state.getNonStriker().getId()
                                        .equals(dismissedPlayer.getId());

                // Reconcile the dismissed player's actual position with
                // the end recorded for the dismissal.
                if (dismissedIsStriker
                        && dismissalEnd == DismissalEnd.NON_STRIKER) {

                Player striker = state.getStriker();
                state.setStriker(state.getNonStriker());
                state.setNonStriker(striker);

                } else if (dismissedIsNonStriker
                        && dismissalEnd == DismissalEnd.STRIKER) {

                Player striker = state.getStriker();
                state.setStriker(state.getNonStriker());
                state.setNonStriker(striker);
                }

                // Replace the dismissed player at the selected end.
                if (dismissalEnd == DismissalEnd.STRIKER) {
                state.setStriker(newBatter);
                } else {
                state.setNonStriker(newBatter);
                }
        }

        // A final wicket can have no replacement batter.
        if (finalWicketWithoutReplacement) {
                if (dismissalEnd == DismissalEnd.STRIKER) {
                        state.setStriker(null);
                } else {
                        state.setNonStriker(null);
                }
        }

        // Rotate strike for completed runs, except for run-outs,
        // where the dismissal-end reconciliation above handles positioning.
        if (!finalWicketWithoutReplacement
                && !(isWicket
                && delivery.getWicketType() == WicketType.RUN_OUT)) {

                int runsForStrikeRotation = delivery.getRunsOffBat();

                if (delivery.getExtraType() == ExtraType.BYE
                        || delivery.getExtraType() == ExtraType.LEG_BYE) {
                runsForStrikeRotation += delivery.getExtraRuns();
                }

                if (runsForStrikeRotation % 2 != 0) {
                Player striker = state.getStriker();
                state.setStriker(state.getNonStriker());
                state.setNonStriker(striker);
                }
        }

        // Only legal deliveries advance the over.
        if (Boolean.TRUE.equals(delivery.getLegalDelivery())) {

                int legalBalls = state.getLegalBallsInOver() + 1;

                if (legalBalls == 6) {
                state.setLegalBallsInOver(0);
                state.setCurrentOver(state.getCurrentOver() + 1);

                // Do not rotate batters after the final wicket.
                if (!finalWicketWithoutReplacement) {
                Player striker = state.getStriker();
                state.setStriker(state.getNonStriker());
                state.setNonStriker(striker);
                }

                } else {
                state.setLegalBallsInOver(legalBalls);
                }
        }

        inningsStateRepository.save(state);
    }

    private void createFieldingEvent(Delivery delivery) {

                if (!Boolean.TRUE.equals(delivery.getWicket())) {
                        return;
                }

                WicketType wicketType = delivery.getWicketType();

                if (wicketType != WicketType.CAUGHT
                        && wicketType != WicketType.STUMPED
                        && wicketType != WicketType.RUN_OUT) {
                        return;
                }

                if (delivery.getFielder() == null
                        || delivery.getDismissedPlayer() == null) {
                        return;
                }

                FieldingEvent fieldingEvent = new FieldingEvent();

                fieldingEvent.setInnings(delivery.getInnings());
                fieldingEvent.setDelivery(delivery);
                fieldingEvent.setFielder(delivery.getFielder());
                fieldingEvent.setDismissedPlayer(
                        delivery.getDismissedPlayer());
                fieldingEvent.setWicketType(wicketType);

                fieldingEventRepository.save(fieldingEvent);
   }

    private void updatePartnership(
                Innings innings,
                Delivery delivery) {

                Partnership partnership =
                        partnershipService.getActivePartnership(innings);

                if (partnership == null) {
                        return;
                }

                partnership.setRuns(
                        partnership.getRuns()
                                + delivery.getTotalRuns());

                if (delivery.getLegalDelivery()) {
                        partnership.setBalls(
                                partnership.getBalls() + 1);
                }

                if (Boolean.TRUE.equals(delivery.getWicket())) {
                        partnership.setActive(false);
                }

                partnershipService.save(partnership);
    }


    private void undoPartnership(
                Innings innings,
                Delivery delivery) {

        java.util.List<Partnership> partnerships =
                partnershipService.getByInnings(innings);

        if (partnerships.isEmpty()) {
                return;
        }

        Partnership partnershipToRestore;

        if (Boolean.TRUE.equals(delivery.getWicket())) {

                Partnership activePartnership =
                        partnershipService.getActivePartnership(innings);

                /*
                * A replacement partnership is initialized after a wicket.
                * Its batters match the post-delivery innings state.
                * Delete it only if it is the newest partnership and
                * contains no runs or balls.
                */
                if (activePartnership != null
                        && partnerships.size() > 1
                        && activePartnership.getPartnershipNumber()
                                .equals(
                                        partnerships.get(partnerships.size() - 1)
                                                .getPartnershipNumber())
                        && activePartnership.getRuns() == 0
                        && activePartnership.getBalls() == 0) {

                partnershipService.delete(activePartnership);

                partnerships =
                        partnershipService.getByInnings(innings);
                }

                if (partnerships.isEmpty()) {
                return;
                }

                partnershipToRestore =
                        partnerships.get(partnerships.size() - 1);

                // Restore exactly one active partnership after undoing a wicket.
                for (Partnership partnership : partnerships) {
                        partnership.setActive(
                                partnership.getId().equals(partnershipToRestore.getId()));
                }

                partnerships.forEach(partnershipService::save);

        } else {

                partnershipToRestore =
                        partnershipService.getActivePartnership(innings);

                if (partnershipToRestore == null) {
                return;
                }
        }

        partnershipToRestore.setRuns(
                Math.max(
                        0,
                        partnershipToRestore.getRuns()
                                - delivery.getTotalRuns()));

        if (Boolean.TRUE.equals(delivery.getLegalDelivery())) {
                partnershipToRestore.setBalls(
                        Math.max(
                                0,
                                partnershipToRestore.getBalls() - 1));
        }

        partnershipService.save(partnershipToRestore);
    }

    private void initializePartnershipIfNeeded(
                Innings innings) {

        Partnership activePartnership =
                partnershipService.getActivePartnership(innings);

        if (activePartnership != null) {
                return;
        }

        InningsState state =
                inningsStateRepository
                        .findByInnings(innings)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Innings state not found"));

        int partnershipNumber =
                partnershipService
                        .getNextPartnershipNumber(innings);

        partnershipService.createPartnership(
                innings,
                state.getStriker(),
                state.getNonStriker(),
                partnershipNumber);
    }

    private void createFallOfWicket(
                Innings innings,
                Delivery delivery) {

                if (!Boolean.TRUE.equals(delivery.getWicket())) {
                        return;
                }

                if (delivery.getWicketType() == WicketType.RETIRED_HURT) {
                        return;
                }

                if (delivery.getDismissedPlayer() == null) {
                        return;
                }

                Integer wicketNumber = innings.getWickets();

                fallOfWicketService.createFallOfWicket(
                        innings,
                        delivery,
                        delivery.getDismissedPlayer(),
                        wicketNumber);
    }

    private boolean countsAsWicket(Delivery delivery) {
        return Boolean.TRUE.equals(delivery.getWicket())
                && delivery.getWicketType() != WicketType.RETIRED_HURT;
    }

}


