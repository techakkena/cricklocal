package com.cricklocal.service;

import com.cricklocal.entity.Match;
import com.cricklocal.entity.MatchTeam;
import com.cricklocal.entity.SeriesFixture;
import com.cricklocal.entity.SeriesFixtureSlot;
import com.cricklocal.entity.Team;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.enums.MatchTeamSide;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.MatchTeamRepository;
import com.cricklocal.repository.SeriesFixtureRepository;
import com.cricklocal.repository.SeriesFixtureSlotRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FixtureMatchCreationService {

    private final SeriesFixtureRepository fixtureRepository;
    private final SeriesFixtureSlotRepository slotRepository;
    private final MatchRepository matchRepository;
    private final MatchTeamRepository matchTeamRepository;

    public FixtureMatchCreationService(
            SeriesFixtureRepository fixtureRepository,
            SeriesFixtureSlotRepository slotRepository,
            MatchRepository matchRepository,
            MatchTeamRepository matchTeamRepository) {

        this.fixtureRepository = fixtureRepository;
        this.slotRepository = slotRepository;
        this.matchRepository = matchRepository;
        this.matchTeamRepository = matchTeamRepository;
    }

    @Transactional
    public void ensureMatchCreated(Long fixtureId) {

        SeriesFixture fixture = fixtureRepository
                .findByIdForUpdate(fixtureId)
                .orElse(null);

        if (fixture == null || fixture.getMatch() != null) {
            return;
        }

        // Match.scheduledAt is mandatory.
        // Do not create an actual Match until the fixture is scheduled.
        if (fixture.getScheduledAt() == null) {
            return;
        }

        List<SeriesFixtureSlot> slots =
                slotRepository.findByFixtureOrderBySideAsc(fixture);

        SeriesFixtureSlot teamASlot = slots.stream()
                .filter(slot -> slot.getSide() == MatchTeamSide.TEAM_A)
                .findFirst()
                .orElse(null);

        SeriesFixtureSlot teamBSlot = slots.stream()
                .filter(slot -> slot.getSide() == MatchTeamSide.TEAM_B)
                .findFirst()
                .orElse(null);

        // Both participants must be resolved.
        if (teamASlot == null
                || teamBSlot == null
                || teamASlot.getTeam() == null
                || teamBSlot.getTeam() == null) {
            return;
        }

        Team teamA = teamASlot.getTeam();
        Team teamB = teamBSlot.getTeam();

        if (teamA.getId().equals(teamB.getId())) {
            throw new IllegalStateException(
                    "A fixture cannot have the same team on both sides");
        }

        // Prefer the planned fixture number.
        // If already used by another actual Match, find the next free number.
        int matchNumber = fixture.getFixtureNumber();

        while (matchRepository.existsBySeriesAndMatchNumber(
                fixture.getSeries(), matchNumber)) {
            matchNumber++;
        }

        Match match = new Match();
        match.setSeries(fixture.getSeries());
        match.setMatchNumber(matchNumber);
        match.setName(fixture.getName());
        match.setFormat(fixture.getFormat());
        match.setTotalOvers(fixture.getTotalOvers());
        match.setMaxPlayersPerTeam(fixture.getMaxPlayersPerTeam());
        match.setScheduledAt(fixture.getScheduledAt());
        match.setVenue(fixture.getVenue());
        match.setStage(fixture.getStage());
        match.setStageName(fixture.getStage().getName());
        match.setStatus(MatchStatus.SCHEDULED);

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

        // Prevent duplicate Match creation for this planned fixture.
        fixture.setMatch(savedMatch);
        fixtureRepository.save(fixture);
    }
}