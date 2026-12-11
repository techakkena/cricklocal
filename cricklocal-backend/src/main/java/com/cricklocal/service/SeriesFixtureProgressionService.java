package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchResult;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesFixtureSlot;
import com.cricklocal.entity.Team;
import com.cricklocal.enums.FixtureParticipantType;
import com.cricklocal.enums.FixtureSourceOutcome;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.repository.MatchResultRepository;
import com.cricklocal.repository.SeriesFixtureRepository;
import com.cricklocal.repository.SeriesFixtureSlotRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SeriesFixtureProgressionService {

    private final SeriesFixtureRepository fixtureRepository;
    private final SeriesFixtureSlotRepository slotRepository;
    private final MatchResultRepository matchResultRepository;
    private final FixtureMatchCreationService fixtureMatchCreationService;

    public SeriesFixtureProgressionService(
            SeriesFixtureRepository fixtureRepository,
            SeriesFixtureSlotRepository slotRepository,
            MatchResultRepository matchResultRepository,
            FixtureMatchCreationService fixtureMatchCreationService) {

        this.fixtureRepository = fixtureRepository;
        this.slotRepository = slotRepository;
        this.matchResultRepository = matchResultRepository;
        this.fixtureMatchCreationService = fixtureMatchCreationService;
    }

    @Transactional
    public void advanceParticipantsForMatch(Match match) {

        if (match == null
                || match.getSeries() == null
                || match.getStatus() != MatchStatus.COMPLETED) {
            return;
        }

        SeriesFixture sourceFixture = fixtureRepository
                .findByMatch(match)
                .orElse(null);

        if (sourceFixture == null) {
            return;
        }

        MatchResult result = matchResultRepository
                .findByMatch(match)
                .orElse(null);

        if (result == null) {
            return;
        }

        List<SeriesFixtureSlot> dependentSlots =
                slotRepository.findBySourceFixture(sourceFixture);

        Set<Long> affectedFixtureIds = new HashSet<>();

        for (SeriesFixtureSlot slot : dependentSlots) {

            if (slot.getTeam() != null) {
                continue;
            }

            if (slot.getParticipantType()
                    != FixtureParticipantType.MATCH_WINNER
                    && slot.getParticipantType()
                    != FixtureParticipantType.MATCH_LOSER) {
                continue;
            }

            Team resolvedTeam;

            if (slot.getSourceOutcome() == FixtureSourceOutcome.WINNER) {
                resolvedTeam = result.getWinningTeam();
            } else if (slot.getSourceOutcome()
                    == FixtureSourceOutcome.LOSER) {
                resolvedTeam = result.getLosingTeam();
            } else {
                continue;
            }

            // TIE, NO_RESULT and ABANDONED results cannot advance a team.
            if (resolvedTeam == null) {
                continue;
            }

            boolean alreadyOnOppositeSide = slotRepository
                    .findByFixtureOrderBySideAsc(slot.getFixture())
                    .stream()
                    .anyMatch(other ->
                            !other.getId().equals(slot.getId())
                                    && other.getTeam() != null
                                    && other.getTeam().getId()
                                            .equals(resolvedTeam.getId()));

            if (alreadyOnOppositeSide) {
                continue;
            }

            slot.setTeam(resolvedTeam);
            slotRepository.save(slot);

            affectedFixtureIds.add(slot.getFixture().getId());
        }

        // Create actual matches for downstream fixtures that are now ready.
        for (Long fixtureId : affectedFixtureIds) {
            fixtureMatchCreationService.ensureMatchCreated(fixtureId);
        }
    }
}