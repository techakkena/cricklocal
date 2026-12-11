package com.cricklocal.service;

import com.cricklocal.dto.CreateSeriesFixtureRequest;
import com.cricklocal.dto.FixtureDrawPoolOptionRequest;
import com.cricklocal.dto.FixtureDrawPoolOptionResponse;
import com.cricklocal.dto.FixtureParticipantRequest;
import com.cricklocal.dto.SeriesFixtureResponse;
import com.cricklocal.dto.SeriesFixtureSlotResponse;
import com.cricklocal.dto.UpdateSeriesFixtureScheduleRequest;
import com.cricklocal.entity.*;
import com.cricklocal.enums.*;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SeriesFixtureService {

    private final SeriesRepository seriesRepository;
    private final SeriesStageRepository seriesStageRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesFixtureRepository fixtureRepository;
    private final SeriesFixtureSlotRepository slotRepository;
    private final SeriesFixtureDrawPoolOptionRepository poolOptionRepository;
    private final MatchResultRepository matchResultRepository;
    private final FixtureMatchCreationService fixtureMatchCreationService;

    public SeriesFixtureService(
            SeriesRepository seriesRepository,
            SeriesStageRepository seriesStageRepository,
            SeriesTeamRepository seriesTeamRepository,
            SeriesFixtureRepository fixtureRepository,
            SeriesFixtureSlotRepository slotRepository,
            SeriesFixtureDrawPoolOptionRepository poolOptionRepository,
            MatchResultRepository matchResultRepository,
            FixtureMatchCreationService fixtureMatchCreationService) {

        this.seriesRepository = seriesRepository;
        this.seriesStageRepository = seriesStageRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.fixtureRepository = fixtureRepository;
        this.slotRepository = slotRepository;
        this.poolOptionRepository = poolOptionRepository;
        this.matchResultRepository = matchResultRepository;
        this.fixtureMatchCreationService = fixtureMatchCreationService;
    }

    @Transactional
    public SeriesFixtureResponse createFixture(
            Long seriesId,
            CreateSeriesFixtureRequest request) {

        Series series = findSeries(seriesId);

        validateSeriesEditable(series);

        if (fixtureRepository.existsBySeriesAndFixtureNumber(
                series, request.fixtureNumber())) {

            throw new IllegalArgumentException(
                    "Fixture number is already used in this series");
        }

        SeriesStage stage = seriesStageRepository
                .findByIdAndSeries(request.stageId(), series)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Selected stage does not belong to this series"));

        SeriesFixture fixture = new SeriesFixture();

        fixture.setSeries(series);
        fixture.setStage(stage);
        fixture.setFixtureNumber(request.fixtureNumber());

        String fixtureName = request.name() == null
                || request.name().isBlank()
                ? "Fixture " + request.fixtureNumber()
                : request.name().trim();

        fixture.setName(fixtureName);
        fixture.setFormat(request.format());
        fixture.setTotalOvers(request.totalOvers());
        fixture.setMaxPlayersPerTeam(request.maxPlayersPerTeam());
        fixture.setScheduledAt(request.scheduledAt());
        fixture.setVenue(request.venue());

        SeriesFixture savedFixture = fixtureRepository.save(fixture);

        SeriesFixtureSlot teamA = createSlot(
                savedFixture,
                MatchTeamSide.TEAM_A,
                request.teamA()
        );

        SeriesFixtureSlot teamB = createSlot(
                savedFixture,
                MatchTeamSide.TEAM_B,
                request.teamB()
        );

        // A team cannot play against itself.
        if (teamA.getTeam() != null
                && teamB.getTeam() != null
                && teamA.getTeam().getId().equals(
                        teamB.getTeam().getId())) {

            throw new IllegalArgumentException(
                    "Both fixture participants must be different teams");
        }

        // Automatically create an actual Match when both teams
        // are known and a schedule has been provided.
        fixtureMatchCreationService.ensureMatchCreated(
                savedFixture.getId());

        return toResponse(savedFixture);
    }

    @Transactional(readOnly = true)
    public List<SeriesFixtureResponse> getFixtures(Long seriesId) {

        Series series = findSeries(seriesId);

        return fixtureRepository
                .findBySeriesOrderByFixtureNumberAsc(series)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SeriesFixtureResponse getFixture(
            Long seriesId,
            Long fixtureId) {

        Series series = findSeries(seriesId);

        SeriesFixture fixture = fixtureRepository
                .findByIdAndSeries(fixtureId, series)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Fixture not found in this series"));

        return toResponse(fixture);
    }

    private SeriesFixtureSlot createSlot(
            SeriesFixture fixture,
            MatchTeamSide side,
            FixtureParticipantRequest request) {

        validateParticipantRequest(request);

        SeriesFixtureSlot slot = new SeriesFixtureSlot();

        slot.setFixture(fixture);
        slot.setSide(side);
        slot.setParticipantType(request.type());

        List<SeriesFixtureDrawPoolOption> poolOptions =
                new ArrayList<>();

        switch (request.type()) {

            case DRAW_TEAM -> {
                SeriesTeam participant = seriesTeamRepository
                        .findBySeriesAndDrawNumber(
                                fixture.getSeries(),
                                request.drawNumber())
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Draw number "
                                                + request.drawNumber()
                                                + " is not assigned to a team in this series"));

                slot.setTeam(participant.getTeam());

                // This is an explicit organizer-assigned team.
                slot.setDrawConfirmed(true);
            }

            case TBD -> {
                // No team is known yet.
                slot.setDrawConfirmed(false);
            }

            case MATCH_WINNER, MATCH_LOSER -> {
                SeriesFixture source = findValidSourceFixture(
                        fixture,
                        request.sourceFixtureNumber());

                slot.setSourceFixture(source);

                slot.setSourceOutcome(
                        request.type() == FixtureParticipantType.MATCH_WINNER
                                ? FixtureSourceOutcome.WINNER
                                : FixtureSourceOutcome.LOSER
                );

                slot.setDrawConfirmed(false);
            }

            case DRAW_POOL -> {
                for (FixtureDrawPoolOptionRequest optionRequest
                        : request.drawPoolOptions()) {

                    SeriesFixture source = findValidSourceFixture(
                            fixture,
                            optionRequest.sourceFixtureNumber());

                    SeriesFixtureDrawPoolOption option =
                            new SeriesFixtureDrawPoolOption();

                    option.setSlot(slot);
                    option.setSourceFixture(source);
                    option.setSourceOutcome(optionRequest.outcome());

                    poolOptions.add(option);
                }

                slot.setDrawConfirmed(false);
            }
        }

        SeriesFixtureSlot savedSlot = slotRepository.save(slot);

        if (!poolOptions.isEmpty()) {
            poolOptionRepository.saveAll(poolOptions);
        }

        return savedSlot;
    }

    private void validateParticipantRequest(
            FixtureParticipantRequest request) {

        if (request == null || request.type() == null) {
            throw new IllegalArgumentException(
                    "Fixture participant type is required");
        }

        boolean hasPoolOptions =
                request.drawPoolOptions() != null
                        && !request.drawPoolOptions().isEmpty();

        switch (request.type()) {

            case DRAW_TEAM -> {
                if (request.drawNumber() == null
                        || request.drawNumber() < 1
                        || request.sourceFixtureNumber() != null
                        || hasPoolOptions) {

                    throw new IllegalArgumentException(
                            "DRAW_TEAM requires only a valid draw number");
                }
            }

            case TBD -> {
                if (request.drawNumber() != null
                        || request.sourceFixtureNumber() != null
                        || hasPoolOptions) {

                    throw new IllegalArgumentException(
                            "TBD cannot contain team or source information");
                }
            }

            case MATCH_WINNER, MATCH_LOSER -> {
                if (request.sourceFixtureNumber() == null
                        || request.sourceFixtureNumber() < 1
                        || request.drawNumber() != null
                        || hasPoolOptions) {

                    throw new IllegalArgumentException(
                            request.type()
                                    + " requires only a valid source fixture number");
                }
            }

            case DRAW_POOL -> {
                if (!hasPoolOptions
                        || request.drawNumber() != null
                        || request.sourceFixtureNumber() != null) {

                    throw new IllegalArgumentException(
                            "DRAW_POOL requires one or more source options");
                }

                validateUniquePoolOptions(request.drawPoolOptions());
            }
        }
    }

    private void validateUniquePoolOptions(
            List<FixtureDrawPoolOptionRequest> options) {

        Set<String> uniqueOptions = new HashSet<>();

        for (FixtureDrawPoolOptionRequest option : options) {

            if (option.sourceFixtureNumber() == null
                    || option.sourceFixtureNumber() < 1
                    || option.outcome() == null) {

                throw new IllegalArgumentException(
                        "Every draw-pool option requires a valid fixture and outcome");
            }

            String key = option.sourceFixtureNumber()
                    + ":" + option.outcome();

            if (!uniqueOptions.add(key)) {
                throw new IllegalArgumentException(
                        "Duplicate draw-pool source option");
            }
        }
    }

    private SeriesFixture findValidSourceFixture(
            SeriesFixture targetFixture,
            Integer sourceFixtureNumber) {

        Series series = targetFixture.getSeries();

        SeriesFixture source = fixtureRepository
                .findBySeriesAndFixtureNumber(
                        series,
                        sourceFixtureNumber)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Source fixture "
                                        + sourceFixtureNumber
                                        + " does not exist in this series"));

        if (source.getId().equals(targetFixture.getId())) {
            throw new IllegalArgumentException(
                    "A fixture cannot depend on itself");
        }

        if (source.getStage().getStageNumber()
                >= targetFixture.getStage().getStageNumber()) {

            throw new IllegalArgumentException(
                    "A progression source must belong to an earlier stage");
        }

        return source;
    }

    private Series findSeries(Long seriesId) {

        return seriesRepository.findById(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Series not found"));
    }

    private void validateSeriesEditable(Series series) {

        if (series.getStatus() == SeriesStatus.COMPLETED
                || series.getStatus() == SeriesStatus.CANCELLED) {

            throw new IllegalArgumentException(
                    "Fixtures cannot be changed after series completion or cancellation");
        }
    }

    private SeriesFixtureResponse toResponse(
            SeriesFixture fixture) {

        List<SeriesFixtureSlotResponse> participants =
                slotRepository
                        .findByFixtureOrderBySideAsc(fixture)
                        .stream()
                        .map(this::toSlotResponse)
                        .toList();

        return new SeriesFixtureResponse(
                fixture.getId(),
                fixture.getSeries().getId(),
                fixture.getFixtureNumber(),
                fixture.getStage().getId(),
                fixture.getStage().getStageNumber(),
                fixture.getStage().getName(),
                fixture.getName(),
                fixture.getFormat(),
                fixture.getTotalOvers(),
                fixture.getMaxPlayersPerTeam(),
                fixture.getScheduledAt(),
                fixture.getVenue(),
                fixture.getMatch() == null
                        ? null
                        : fixture.getMatch().getId(),
                participants
        );
    }

    private SeriesFixtureSlotResponse toSlotResponse(
            SeriesFixtureSlot slot) {

        List<FixtureDrawPoolOptionResponse> options =
                poolOptionRepository
                        .findBySlotOrderByIdAsc(slot)
                        .stream()
                        .map(option ->
                        new FixtureDrawPoolOptionResponse(
                                option.getId(),
                                option.getSourceFixture().getId(),
                                option.getSourceFixture().getFixtureNumber(),
                                option.getSourceOutcome()
                        ))
                        .toList();

        return new SeriesFixtureSlotResponse(
                slot.getId(),
                slot.getSide(),
                slot.getParticipantType(),
                slot.getTeam() == null
                        ? null
                        : slot.getTeam().getId(),
                slot.getTeam() == null
                        ? null
                        : slot.getTeam().getName(),
                slot.getSourceFixture() == null
                        ? null
                        : slot.getSourceFixture().getId(),
                slot.getSourceFixture() == null
                        ? null
                        : slot.getSourceFixture().getFixtureNumber(),
                slot.getSourceOutcome(),
                slot.isDrawConfirmed(),
                options
        );
    }

    @Transactional
    public SeriesFixtureResponse updateFixtureSchedule(
                Long seriesId,
                Long fixtureId,
                UpdateSeriesFixtureScheduleRequest request) {

        Series series = findSeries(seriesId);

        validateSeriesEditable(series);

        SeriesFixture fixture = fixtureRepository
                .findByIdAndSeries(fixtureId, series)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Fixture not found in this series"));

        Match existingMatch = fixture.getMatch();

        // Do not permit schedule changes after a match has started
        // or reached a final status.
        if (existingMatch != null
                && existingMatch.getStatus() != MatchStatus.SCHEDULED) {

                throw new IllegalArgumentException(
                        "Schedule cannot be changed after the match has started");
        }

        fixture.setScheduledAt(request.scheduledAt());
        fixture.setVenue(request.venue());

        // Keep an already-created actual Match in sync.
        if (existingMatch != null) {
                existingMatch.setScheduledAt(request.scheduledAt());
                existingMatch.setVenue(request.venue());
        }

        fixtureRepository.save(fixture);

        // If both participants are already resolved, create the actual Match.
        // Otherwise, the fixture remains planned until its participants resolve.
        if (existingMatch == null) {
                fixtureMatchCreationService.ensureMatchCreated(fixtureId);
        }

        return toResponse(
                fixtureRepository.findByIdAndSeries(fixtureId, series)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Fixture not found after schedule update"))
        );
}

    @Transactional
    public SeriesFixtureResponse confirmDrawPoolSelection(
            Long seriesId,
            Long fixtureId,
            Long slotId,
            Long drawPoolOptionId) {

        Series series = findSeries(seriesId);

        validateSeriesEditable(series);

        SeriesFixture fixture = fixtureRepository
                .findByIdAndSeries(fixtureId, series)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Fixture not found in this series"));

        SeriesFixtureSlot slot = slotRepository
                .findByIdAndFixture(slotId, fixture)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Fixture participant slot not found"));

        if (slot.getParticipantType() != FixtureParticipantType.DRAW_POOL) {
            throw new IllegalArgumentException(
                    "Draw selection is only available for DRAW_POOL participants");
        }

        if (slot.isDrawConfirmed()) {
            throw new IllegalArgumentException(
                    "This draw-pool selection has already been confirmed");
        }

        SeriesFixtureDrawPoolOption option = poolOptionRepository
                .findByIdAndSlot(drawPoolOptionId, slot)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Selected option does not belong to this draw pool"));

        SeriesFixture sourceFixture = option.getSourceFixture();

        if (sourceFixture.getMatch() == null) {
            throw new IllegalArgumentException(
                    "The source fixture has not become a playable match yet");
        }

        Match sourceMatch = sourceFixture.getMatch();

        if (sourceMatch.getStatus() != MatchStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "The source match must be completed before confirming this selection");
        }

        MatchResult result = matchResultRepository
                .findByMatch(sourceMatch)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "The source match has no recorded result"));

        Team selectedTeam =
                option.getSourceOutcome() == FixtureSourceOutcome.WINNER
                        ? result.getWinningTeam()
                        : result.getLosingTeam();

        if (selectedTeam == null) {
            throw new IllegalArgumentException(
                    "The selected source outcome has no recorded team. "
                            + "The organizer must resolve this draw manually.");
        }

        if (!seriesTeamRepository.existsBySeriesAndTeam(series, selectedTeam)) {
            throw new IllegalArgumentException(
                    "The selected team does not belong to this series");
        }

        boolean duplicateOpponent = slotRepository
                .findByFixtureOrderBySideAsc(fixture)
                .stream()
                .filter(other -> !other.getId().equals(slot.getId()))
                .anyMatch(other ->
                        other.getTeam() != null
                                && other.getTeam().getId()
                                        .equals(selectedTeam.getId()));

        if (duplicateOpponent) {
            throw new IllegalArgumentException(
                    "Both fixture participants cannot be the same team");
        }

        slot.setTeam(selectedTeam);
        slot.setDrawConfirmed(true);

        slotRepository.save(slot);

        // Automatically create the actual Match when the second
        // participant is now resolved and the fixture is scheduled.
        fixtureMatchCreationService.ensureMatchCreated(
                fixture.getId());

        return toResponse(fixture);
    }
}