package com.cricklocal.service;

import com.cricklocal.dto.SeriesStageResponse;
import com.cricklocal.dto.TeamEntryStageResponse;
import com.cricklocal.dto.UpdateSeriesStagesRequest;
import com.cricklocal.dto.UpdateTeamEntryStageRequest;
import com.cricklocal.entity.Series;
import com.cricklocal.entity.SeriesStage;
import com.cricklocal.entity.SeriesTeam;
import com.cricklocal.entity.Team;
import com.cricklocal.enums.SeriesStatus;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.MatchRepository;
import com.cricklocal.repository.SeriesRepository;
import com.cricklocal.repository.SeriesStageRepository;
import com.cricklocal.repository.SeriesTeamRepository;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.SeriesFixtureRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SeriesStageService {

    private final SeriesRepository seriesRepository;
    private final SeriesStageRepository seriesStageRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final MatchRepository matchRepository;
    private final TeamRepository teamRepository;
    private final SeriesFixtureRepository fixtureRepository;

    public SeriesStageService(
            SeriesRepository seriesRepository,
            SeriesStageRepository seriesStageRepository,
            SeriesTeamRepository seriesTeamRepository,
            MatchRepository matchRepository,
            TeamRepository teamRepository,
            SeriesFixtureRepository fixtureRepository) {

        this.seriesRepository = seriesRepository;
        this.seriesStageRepository = seriesStageRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.matchRepository = matchRepository;
        this.teamRepository = teamRepository;
        this.fixtureRepository = fixtureRepository;
    }

    @Transactional(readOnly = true)
    public List<SeriesStageResponse> getStages(Long seriesId) {

        Series series = findSeries(seriesId);

        return seriesStageRepository
                .findBySeriesOrderByStageNumberAsc(series)
                .stream()
                .map(this::toStageResponse)
                .toList();
    }

    @Transactional
    public List<SeriesStageResponse> updateStages(
            Long seriesId,
            UpdateSeriesStagesRequest request) {

        Series series = findSeries(seriesId);

        validateSeriesEditable(series);

        List<UpdateSeriesStagesRequest.StageRequest> requestedStages =
                new ArrayList<>(request.stages());

        requestedStages.sort(
                Comparator.comparing(
                        UpdateSeriesStagesRequest.StageRequest::stageNumber
                )
        );

        validateStageConfiguration(requestedStages);

        List<SeriesStage> existingStages =
                seriesStageRepository
                        .findBySeriesOrderByStageNumberAsc(series);

        Map<Long, SeriesStage> existingById = new HashMap<>();

        for (SeriesStage stage : existingStages) {
            existingById.put(stage.getId(), stage);
        }

        Set<Long> submittedIds = new HashSet<>();

        // Validate that every supplied stage ID belongs to this series.
        for (UpdateSeriesStagesRequest.StageRequest stageRequest
                : requestedStages) {

            if (stageRequest.id() == null) {
                continue;
            }

            if (!submittedIds.add(stageRequest.id())) {
                throw new IllegalArgumentException(
                        "A stage cannot appear more than once");
            }

            if (!existingById.containsKey(stageRequest.id())) {
                throw new IllegalArgumentException(
                        "Stage does not belong to this series: "
                                + stageRequest.id());
            }
        }

        Map<Long, Integer> requestedStageNumbers = new HashMap<>();

        for (UpdateSeriesStagesRequest.StageRequest stageRequest
                : requestedStages) {

            if (stageRequest.id() != null) {
                requestedStageNumbers.put(
                        stageRequest.id(),
                        stageRequest.stageNumber()
                );
            }
        }

        for (SeriesStage existingStage : existingStages) {

            Integer requestedNumber =
                    requestedStageNumbers.get(existingStage.getId());

            if (requestedNumber != null
                    && !requestedNumber.equals(existingStage.getStageNumber())
                    && fixtureRepository.existsByStage(existingStage)) {

                throw new IllegalArgumentException(
                        "Cannot reorder stage '"
                                + existingStage.getName()
                                + "' because planned fixtures already reference it");
            }
        }

        // Remove omitted stages only if no team or match references them.
        List<SeriesStage> stagesToRemove = existingStages.stream()
                .filter(stage -> !submittedIds.contains(stage.getId()))
                .toList();

        for (SeriesStage stage : stagesToRemove) {

            if (seriesTeamRepository.existsByEntryStage(stage)) {
                throw new IllegalArgumentException(
                        "Cannot remove stage '" + stage.getName()
                                + "' because teams are assigned to it");
            }

            if (matchRepository.existsByStage(stage)) {
                throw new IllegalArgumentException(
                        "Cannot remove stage '" + stage.getName()
                                + "' because fixtures are linked to it");
            }

            if (fixtureRepository.existsByStage(stage)) {
                throw new IllegalArgumentException(
                        "Cannot remove stage '" + stage.getName()
                                + "' because planned tournament fixtures reference it");
            }
        }

        if (!stagesToRemove.isEmpty()) {
            seriesStageRepository.deleteAll(stagesToRemove);
            seriesStageRepository.flush();
        }

        // Temporarily move existing stage numbers to negative values.
        // This avoids unique-constraint conflicts when reordering stages.
        List<SeriesStage> remainingStages = existingStages.stream()
                .filter(stage -> submittedIds.contains(stage.getId()))
                .toList();

        int temporaryNumber = -1;

        for (SeriesStage stage : remainingStages) {
            stage.setStageNumber(temporaryNumber--);
        }

        if (!remainingStages.isEmpty()) {
            seriesStageRepository.saveAllAndFlush(remainingStages);
        }

        // Create new stages and update existing stages.
        List<SeriesStage> updatedStages = new ArrayList<>();

        for (UpdateSeriesStagesRequest.StageRequest stageRequest
                : requestedStages) {

            SeriesStage stage;

            if (stageRequest.id() == null) {
                stage = new SeriesStage();
                stage.setSeries(series);
            } else {
                stage = existingById.get(stageRequest.id());
            }

            stage.setStageNumber(stageRequest.stageNumber());
            stage.setName(stageRequest.name().trim());

            updatedStages.add(stage);
        }

        List<SeriesStage> savedStages =
                seriesStageRepository.saveAllAndFlush(updatedStages);

        // Existing teams without an entry stage enter at Stage 1.
        SeriesStage firstStage = savedStages.stream()
                .min(Comparator.comparing(SeriesStage::getStageNumber))
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Tournament must contain at least one stage"));

        List<SeriesTeam> participants =
                seriesTeamRepository.findBySeries(series);

        boolean teamAssignmentsChanged = false;

        for (SeriesTeam participant : participants) {

            if (participant.getEntryStage() == null) {
                participant.setEntryStage(firstStage);
                teamAssignmentsChanged = true;
            }
        }

        if (teamAssignmentsChanged) {
            seriesTeamRepository.saveAll(participants);
        }

        return savedStages.stream()
                .sorted(Comparator.comparing(SeriesStage::getStageNumber))
                .map(this::toStageResponse)
                .toList();
    }

    @Transactional
    public TeamEntryStageResponse updateTeamEntryStage(
            Long seriesId,
            Long teamId,
            UpdateTeamEntryStageRequest request) {

        Series series = findSeries(seriesId);

        validateSeriesEditable(series);

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Team not found"));

        SeriesTeam participant = seriesTeamRepository
                .findBySeries(series)
                .stream()
                .filter(item ->
                        item.getTeam().getId().equals(team.getId()))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Team is not registered in this series"));

        SeriesStage stage = seriesStageRepository
                .findByIdAndSeries(request.stageId(), series)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Selected stage does not belong to this series"));

        participant.setEntryStage(stage);

        seriesTeamRepository.save(participant);

        return new TeamEntryStageResponse(
                series.getId(),
                team.getId(),
                team.getName(),
                stage.getId(),
                stage.getStageNumber(),
                stage.getName()
        );
    }

    private void validateStageConfiguration(
            List<UpdateSeriesStagesRequest.StageRequest> stages) {

        Set<String> usedNames = new HashSet<>();

        for (int index = 0; index < stages.size(); index++) {

            UpdateSeriesStagesRequest.StageRequest stage = stages.get(index);

            if (stage.stageNumber() == null
                    || stage.stageNumber() != index + 1) {

                throw new IllegalArgumentException(
                        "Stage numbers must be consecutive, starting from 1");
            }

            String normalizedName =
                    stage.name().trim().toLowerCase(Locale.ROOT);

            if (!usedNames.add(normalizedName)) {
                throw new IllegalArgumentException(
                        "Tournament stage names cannot be duplicated");
            }
        }
    }

    private void validateSeriesEditable(Series series) {

        if (series.getStatus() == SeriesStatus.COMPLETED
                || series.getStatus() == SeriesStatus.CANCELLED) {

            throw new IllegalArgumentException(
                    "Tournament stages cannot be changed after series completion or cancellation");
        }
    }

    private Series findSeries(Long seriesId) {

        return seriesRepository.findById(seriesId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Series not found"));
    }

    private SeriesStageResponse toStageResponse(SeriesStage stage) {

        return new SeriesStageResponse(
                stage.getId(),
                stage.getStageNumber(),
                stage.getName()
        );
    }
}