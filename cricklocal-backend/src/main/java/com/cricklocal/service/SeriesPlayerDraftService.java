package com.cricklocal.service;

import com.cricklocal.dto.ConfigureSeriesPlayerDraftRequest;
import com.cricklocal.dto.CreateSeriesPlayerDraftPickRequest;
import com.cricklocal.dto.PublicTeamSquadPlayerResponse;
import com.cricklocal.dto.SeriesPlayerDraftResponse;
import com.cricklocal.entity.*;
import com.cricklocal.enums.PlayerRole;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SeriesPlayerDraftService {

    private final SeriesRepository seriesRepository;
    private final SeriesTeamRepository seriesTeamRepository;
    private final SeriesPlayerDraftRepository draftRepository;
    private final SeriesPlayerDraftSelectionRepository selectionRepository;
    private final TeamRepository teamRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final PlayerRepository playerRepository;
    private final PlayerDataScopeService playerDataScopeService;

    public SeriesPlayerDraftService(
            SeriesRepository seriesRepository,
            SeriesTeamRepository seriesTeamRepository,
            SeriesPlayerDraftRepository draftRepository,
            SeriesPlayerDraftSelectionRepository selectionRepository,
            TeamRepository teamRepository,
            TeamPlayerRepository teamPlayerRepository,
            PlayerRepository playerRepository,
            PlayerDataScopeService playerDataScopeService) {
        this.seriesRepository = seriesRepository;
        this.seriesTeamRepository = seriesTeamRepository;
        this.draftRepository = draftRepository;
        this.selectionRepository = selectionRepository;
        this.teamRepository = teamRepository;
        this.teamPlayerRepository = teamPlayerRepository;
        this.playerRepository = playerRepository;
        this.playerDataScopeService = playerDataScopeService;
    }

    @Transactional(readOnly = true)
    public SeriesPlayerDraftResponse getDraft(Long seriesId, Authentication authentication) {
        Series series = requireSeries(seriesId);
        return draftRepository.findBySeries_Id(seriesId)
                .map(draft -> toResponse(draft, authentication, false))
                .orElseGet(() -> emptyResponse(series, authentication));
    }

    @Transactional
    public SeriesPlayerDraftResponse configure(
            Long seriesId,
            ConfigureSeriesPlayerDraftRequest request,
            Authentication authentication) {

        Series series = requireSeries(seriesId);
        if (Objects.equals(request.teamAId(), request.teamBId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Select two different teams.");
        }

        if (!playerDataScopeService.canAccessTeam(request.teamAId(), authentication)
                || !playerDataScopeService.canAccessTeam(request.teamBId(), authentication)) {
            throw new AccessDeniedException("One or both teams are outside your workspace.");
        }

        if (!seriesTeamRepository.existsBySeries_IdAndTeam_Id(seriesId, request.teamAId())
                || !seriesTeamRepository.existsBySeries_IdAndTeam_Id(seriesId, request.teamBId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both teams must be participating teams in this series.");
        }

        if (!request.firstPickTeamId().equals(request.teamAId())
                && !request.firstPickTeamId().equals(request.teamBId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The first-pick team must be one of the two selected teams.");
        }

        Team teamA = requireTeam(request.teamAId());
        Team teamB = requireTeam(request.teamBId());
        validateTeamAndCaptain(teamA, authentication);
        validateTeamAndCaptain(teamB, authentication);

        SeriesPlayerDraft draft = draftRepository.findBySeriesIdForUpdate(seriesId)
                .orElseGet(SeriesPlayerDraft::new);

        if (draft.getId() != null) {
            if (draft.isFinalized()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "This player distribution has already been finalized.");
            }
            List<SeriesPlayerDraftSelection> current =
                    selectionRepository.findByDraft_IdOrderByIdAsc(draft.getId());
            if (current.stream().anyMatch(SeriesPlayerDraftSelection::isDrafted)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Teams cannot be changed after the first player has been picked. Undo all picks first.");
            }
            selectionRepository.deleteByDraft_Id(draft.getId());
        }

        draft.setSeries(series);
        draft.setTeamA(teamA);
        draft.setTeamB(teamB);
        draft.setFirstPickTeam(requireTeam(request.firstPickTeamId()));
        draft.setPlayersPerTeam(request.playersPerTeam());
        draft.setFinalized(false);
        draft = draftRepository.saveAndFlush(draft);

        List<SeriesPlayerDraftSelection> initialSelections = new ArrayList<>();
        initialSelections.addAll(snapshotInitialRoster(draft, teamA, authentication));
        initialSelections.addAll(snapshotInitialRoster(draft, teamB, authentication));

        long distinctInitialPlayers = initialSelections.stream()
                .map(item -> item.getPlayer().getId())
                .distinct()
                .count();
        if (distinctInitialPlayers != initialSelections.size()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A player cannot appear in both selected team rosters. Resolve the duplicate team assignment before starting the draft.");
        }

        if (initialSelections.stream().filter(item -> item.getTeam().getId().equals(teamA.getId())).count()
                > request.playersPerTeam()
                || initialSelections.stream().filter(item -> item.getTeam().getId().equals(teamB.getId())).count()
                > request.playersPerTeam()) {
            selectionRepository.deleteByDraft_Id(draft.getId());
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A selected team already has more players than the configured squad size. Increase the squad size or update the team roster.");
        }

        selectionRepository.saveAll(initialSelections);
        return toResponse(draft, authentication, false);
    }

    @Transactional
    public SeriesPlayerDraftResponse addPick(
            Long seriesId,
            CreateSeriesPlayerDraftPickRequest request,
            Authentication authentication) {

        SeriesPlayerDraft draft = requireDraftForUpdate(seriesId);
        ensureDraftCanChange(draft);

        List<SeriesPlayerDraftSelection> selections =
                selectionRepository.findByDraft_IdOrderByIdAsc(draft.getId());
        Long nextTeamId = getNextPickTeamId(draft, selections);
        if (nextTeamId == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Both team squads have reached their target size.");
        }
        if (!nextTeamId.equals(request.teamId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "It is not this team's turn. The next pick belongs to "
                            + (nextTeamId.equals(draft.getTeamA().getId())
                            ? draft.getTeamA().getName() : draft.getTeamB().getName()) + ".");
        }

        if (!playerDataScopeService.canAccessPlayer(request.playerId(), authentication)) {
            throw new AccessDeniedException("You do not have access to this player.");
        }

        Player player = playerRepository.findById(request.playerId())
                .orElseThrow(() -> new ResourceNotFoundException("Player not found."));
        if (!Boolean.TRUE.equals(player.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This player is inactive and cannot be drafted.");
        }
        if (selectionRepository.existsByDraft_IdAndPlayer_Id(draft.getId(), player.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This player is already included in the selected squads.");
        }
        if (selectionRepository.existsByPlayerReservedInAnotherOpenDraft(
                player.getId(), seriesId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    player.getDisplayName() + " has already been selected in another active series draft.");
        }

        List<TeamPlayer> memberships = teamPlayerRepository.findByPlayerAndActiveTrue(player);
        if (!memberships.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    player.getDisplayName() + " is no longer available because the player is already assigned to a team.");
        }

        Team team = request.teamId().equals(draft.getTeamA().getId())
                ? draft.getTeamA() : draft.getTeamB();

        SeriesPlayerDraftSelection selection = new SeriesPlayerDraftSelection();
        selection.setDraft(draft);
        selection.setTeam(team);
        selection.setPlayer(player);
        selection.setDisplayNameSnapshot(player.getDisplayName());
        selection.setCategorySnapshot(categoryFor(player));
        selection.setJerseyNumberSnapshot(null);
        selection.setCaptain(false);
        selection.setDrafted(true);
        selection.setPickNumber(selections.stream()
                .filter(SeriesPlayerDraftSelection::isDrafted)
                .map(SeriesPlayerDraftSelection::getPickNumber)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1);
        selection.setPickedAt(Instant.now());
        selectionRepository.save(selection);

        return toResponse(draft, authentication, false);
    }

    @Transactional
    public SeriesPlayerDraftResponse undoLastPick(
            Long seriesId,
            Authentication authentication) {

        SeriesPlayerDraft draft = requireDraftForUpdate(seriesId);
        ensureDraftCanChange(draft);

        SeriesPlayerDraftSelection lastPick = selectionRepository
                .findTopByDraft_IdAndDraftedTrueOrderByPickNumberDesc(draft.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "There are no draft picks to undo."));

        selectionRepository.delete(lastPick);
        return toResponse(draft, authentication, false);
    }

    @Transactional
    public SeriesPlayerDraftResponse finalizeDraft(
            Long seriesId,
            Authentication authentication) {

        SeriesPlayerDraft draft = requireDraftForUpdate(seriesId);
        ensureDraftCanChange(draft);

        List<SeriesPlayerDraftSelection> selections =
                selectionRepository.findByDraft_IdOrderByIdAsc(draft.getId());
        long teamACount = countForTeam(selections, draft.getTeamA().getId());
        long teamBCount = countForTeam(selections, draft.getTeamB().getId());

        if (teamACount != draft.getPlayersPerTeam()
                || teamBCount != draft.getPlayersPerTeam()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Both teams must have exactly " + draft.getPlayersPerTeam()
                            + " players, including their captains, before finalizing.");
        }

        // Prevent manual roster edits made during the draft from silently
        // creating a team larger than the configured size.
        Set<String> selectedTeamPlayers = selections.stream()
                .map(selection -> selection.getTeam().getId() + ":" + selection.getPlayer().getId())
                .collect(Collectors.toSet());
        for (Team team : List.of(draft.getTeamA(), draft.getTeamB())) {
            boolean unexpectedMember = teamPlayerRepository.findByTeamAndActiveTrue(team).stream()
                    .anyMatch(membership -> !selectedTeamPlayers.contains(
                            team.getId() + ":" + membership.getPlayer().getId()));
            if (unexpectedMember) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        team.getName() + "'s roster changed after the draft was configured. "
                                + "Review the manual roster changes before finalizing. No roster changes were made.");
            }
        }

        // Revalidate every selected player before any roster change. This makes
        // finalization atomic when players were assigned elsewhere during drafting.
        for (SeriesPlayerDraftSelection selection : selections) {
            Player player = selection.getPlayer();
            if (!Boolean.TRUE.equals(player.getActive())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        player.getDisplayName() + " is now inactive. No roster changes were made.");
            }
            if (!playerDataScopeService.canAccessPlayer(player.getId(), authentication)) {
                throw new AccessDeniedException(
                        "You no longer have access to every player in this draft.");
            }
            List<TeamPlayer> activeMemberships =
                    teamPlayerRepository.findByPlayerAndActiveTrue(player);
            boolean assignedElsewhere = activeMemberships.stream()
                    .anyMatch(membership ->
                            !membership.getTeam().getId().equals(selection.getTeam().getId()));
            if (assignedElsewhere) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        player.getDisplayName()
                                + " has been assigned to another team since the draft started. No roster changes were made.");
            }
        }

        for (SeriesPlayerDraftSelection selection : selections) {
            Team team = selection.getTeam();
            Player player = selection.getPlayer();
            Optional<TeamPlayer> existing =
                    teamPlayerRepository.findByTeamAndPlayer(team, player);
            if (existing.isPresent()) {
                TeamPlayer membership = existing.get();
                if (!Boolean.TRUE.equals(membership.getActive())) {
                    membership.setJerseyNumber(nextJerseyNumber(team));
                    membership.setActive(true);
                    membership.setLeftAt(null);
                    teamPlayerRepository.save(membership);
                }
                selection.setJerseyNumberSnapshot(membership.getJerseyNumber());
                selectionRepository.save(selection);
                if (selection.isCaptain()) {
                    team.setCaptain(membership);
                    teamRepository.save(team);
                }
                continue;
            }

            TeamPlayer membership = new TeamPlayer();
            membership.setTeam(team);
            membership.setPlayer(player);
            membership.setJerseyNumber(nextJerseyNumber(team));
            membership.setActive(true);
            TeamPlayer saved = teamPlayerRepository.save(membership);
            selection.setJerseyNumberSnapshot(saved.getJerseyNumber());
            selectionRepository.save(selection);

            if (selection.isCaptain()) {
                team.setCaptain(saved);
                teamRepository.save(team);
            }
        }

        draft.setFinalized(true);
        draftRepository.save(draft);
        return toResponse(draft, authentication, false);
    }

    @Transactional(readOnly = true)
    public SeriesPlayerDraftResponse getPublicDraft(Series series) {
        return draftRepository.findBySeries_Id(series.getId())
                .map(draft -> toResponse(draft, null, true))
                .orElseGet(() -> emptyResponse(series, null));
    }

    @Transactional(readOnly = true)
    public Optional<List<PublicTeamSquadPlayerResponse>> getPublicTeamSquad(
            Series series,
            Long teamId) {

        SeriesPlayerDraft draft = draftRepository.findBySeries_Id(series.getId()).orElse(null);
        if (draft == null) {
            return Optional.empty();
        }
        if (!teamId.equals(draft.getTeamA().getId())
                && !teamId.equals(draft.getTeamB().getId())) {
            return Optional.empty();
        }

        return Optional.of(selectionRepository.findByDraft_IdOrderByIdAsc(draft.getId())
                .stream()
                .filter(selection -> teamId.equals(selection.getTeam().getId()))
                .sorted(Comparator
                        .comparing(SeriesPlayerDraftSelection::isCaptain).reversed()
                        .thenComparing(selection -> selection.isDrafted()
                                ? 1 : 0)
                        .thenComparing(selection -> selection.getPickNumber() == null
                                ? Integer.MAX_VALUE : selection.getPickNumber())
                        .thenComparing(SeriesPlayerDraftSelection::getId))
                .map(selection -> new PublicTeamSquadPlayerResponse(
                        selection.getPlayer().getId(),
                        selection.getDisplayNameSnapshot(),
                        selection.getJerseyNumberSnapshot(),
                        selection.isCaptain(),
                        selection.getCategorySnapshot()))
                .toList());
    }

    private SeriesPlayerDraftResponse emptyResponse(
            Series series,
            Authentication authentication) {
        return new SeriesPlayerDraftResponse(
                series.getId(),
                false,
                false,
                15,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                authentication == null
                        ? List.of()
                        : availablePlayers(series, Set.of(), authentication, false),
                List.of());
    }

    private SeriesPlayerDraftResponse toResponse(
            SeriesPlayerDraft draft,
            Authentication authentication,
            boolean publicView) {

        List<SeriesPlayerDraftSelection> selections =
                selectionRepository.findByDraft_IdOrderByIdAsc(draft.getId());

        List<SeriesPlayerDraftResponse.DraftPlayer> teamAPlayers =
                selections.stream()
                        .filter(item -> item.getTeam().getId().equals(draft.getTeamA().getId()))
                        .sorted(selectionOrder())
                        .map(this::toDraftPlayer)
                        .toList();

        List<SeriesPlayerDraftResponse.DraftPlayer> teamBPlayers =
                selections.stream()
                        .filter(item -> item.getTeam().getId().equals(draft.getTeamB().getId()))
                        .sorted(selectionOrder())
                        .map(this::toDraftPlayer)
                        .toList();

        SeriesPlayerDraftResponse.DraftTeam teamA = toDraftTeam(
                draft.getTeamA(), teamAPlayers, draft.getPlayersPerTeam());
        SeriesPlayerDraftResponse.DraftTeam teamB = toDraftTeam(
                draft.getTeamB(), teamBPlayers, draft.getPlayersPerTeam());

        List<SeriesPlayerDraftSelection> draftedPicks = selections.stream()
                .filter(SeriesPlayerDraftSelection::isDrafted)
                .sorted(Comparator.comparing(
                        SeriesPlayerDraftSelection::getPickNumber,
                        Comparator.nullsLast(Integer::compareTo)))
                .toList();

        List<SeriesPlayerDraftResponse.DraftPick> picks = draftedPicks.stream()
                .map(selection -> new SeriesPlayerDraftResponse.DraftPick(
                        selection.getPickNumber(),
                        selection.getTeam().getId(),
                        selection.getTeam().getName(),
                        selection.getPlayer().getId(),
                        selection.getDisplayNameSnapshot(),
                        selection.getCategorySnapshot()))
                .toList();

        Long nextTeamId = draft.isFinalized()
                ? null : getNextPickTeamId(draft, selections);
        String nextTeamName = nextTeamId == null
                ? null
                : nextTeamId.equals(draft.getTeamA().getId())
                    ? draft.getTeamA().getName() : draft.getTeamB().getName();

        Set<Long> selectedIds = selections.stream()
                .map(selection -> selection.getPlayer().getId())
                .collect(Collectors.toSet());

        return new SeriesPlayerDraftResponse(
                draft.getSeries().getId(),
                true,
                draft.isFinalized(),
                draft.getPlayersPerTeam(),
                draft.getTeamA().getId(),
                draft.getTeamB().getId(),
                draft.getFirstPickTeam().getId(),
                nextTeamId,
                nextTeamName,
                List.of(teamA, teamB),
                availablePlayers(draft.getSeries(), selectedIds, authentication, publicView),
                picks);
    }

    private SeriesPlayerDraftResponse.DraftTeam toDraftTeam(
            Team team,
            List<SeriesPlayerDraftResponse.DraftPlayer> players,
            int target) {
        String captainName = players.stream()
                .filter(SeriesPlayerDraftResponse.DraftPlayer::captain)
                .map(SeriesPlayerDraftResponse.DraftPlayer::playerName)
                .findFirst()
                .orElse("Not assigned");
        return new SeriesPlayerDraftResponse.DraftTeam(
                team.getId(), team.getName(), team.getShortName(),
                captainName, players.size(), target, players);
    }

    private SeriesPlayerDraftResponse.DraftPlayer toDraftPlayer(
            SeriesPlayerDraftSelection selection) {
        return new SeriesPlayerDraftResponse.DraftPlayer(
                selection.getPlayer().getId(),
                selection.getDisplayNameSnapshot(),
                selection.getCategorySnapshot(),
                selection.getJerseyNumberSnapshot(),
                selection.isCaptain());
    }

    private Comparator<SeriesPlayerDraftSelection> selectionOrder() {
        return Comparator
                .comparing(SeriesPlayerDraftSelection::isCaptain).reversed()
                .thenComparing(SeriesPlayerDraftSelection::isDrafted)
                .thenComparing(selection -> selection.getPickNumber() == null
                        ? Integer.MAX_VALUE : selection.getPickNumber())
                .thenComparing(SeriesPlayerDraftSelection::getId);
    }

    private List<SeriesPlayerDraftResponse.DraftPlayer> availablePlayers(
            Series series,
            Set<Long> selectedIds,
            Authentication authentication,
            boolean publicView) {

        Set<Long> accessibleIds = publicView
                ? null : playerDataScopeService.getAccessiblePlayerIds(authentication);

        return playerRepository.findAll().stream()
                .filter(player -> Boolean.TRUE.equals(player.getActive()))
                .filter(player -> publicView
                        ? belongsToSeriesWorkspace(player, series)
                        : (accessibleIds.contains(player.getId())
                            || playerDataScopeService.canAccessPlayer(player.getId(), authentication)))
                .filter(player -> !selectedIds.contains(player.getId()))
                .filter(player -> !selectionRepository.existsByPlayerReservedInAnotherOpenDraft(
                        player.getId(), series.getId()))
                .filter(player -> teamPlayerRepository.findByPlayerAndActiveTrue(player).isEmpty())
                .sorted(Comparator.comparing(Player::getDisplayName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Player::getId))
                .map(player -> new SeriesPlayerDraftResponse.DraftPlayer(
                        player.getId(), player.getDisplayName(), categoryFor(player), null, false))
                .toList();
    }

    private boolean belongsToSeriesWorkspace(Player player, Series series) {
        Long seriesWorkspaceId = series.getWorkspace() == null
                ? null : series.getWorkspace().getId();
        Long playerWorkspaceId = player.getWorkspace() == null
                ? null : player.getWorkspace().getId();

        if (seriesWorkspaceId == null) {
            return playerWorkspaceId == null;
        }
        return playerWorkspaceId == null || seriesWorkspaceId.equals(playerWorkspaceId);
    }

    private List<SeriesPlayerDraftSelection> snapshotInitialRoster(
            SeriesPlayerDraft draft,
            Team team,
            Authentication authentication) {

        List<TeamPlayer> roster = new ArrayList<>(
                teamPlayerRepository.findByTeamAndActiveTrue(team));
        roster.sort(Comparator
                .comparing(TeamPlayer::getJerseyNumber, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(item -> item.getPlayer().getDisplayName(),
                        String.CASE_INSENSITIVE_ORDER));

        TeamPlayer captainMembership = team.getCaptain();
        if (captainMembership == null
                || !Boolean.TRUE.equals(captainMembership.getActive())
                || !captainMembership.getTeam().getId().equals(team.getId())
                || !Boolean.TRUE.equals(captainMembership.getPlayer().getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assign an active captain to " + team.getName()
                            + " before starting the player draft.");
        }

        boolean captainFound = roster.stream()
                .anyMatch(item -> item.getId().equals(captainMembership.getId()));
        if (!captainFound) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The captain must be an active member of " + team.getName() + ".");
        }

        List<SeriesPlayerDraftSelection> result = new ArrayList<>();
        for (TeamPlayer membership : roster) {
            Player player = membership.getPlayer();
            if (!playerDataScopeService.canAccessPlayer(player.getId(), authentication)) {
                throw new AccessDeniedException(
                        "You do not have access to every current member of " + team.getName() + ".");
            }

            SeriesPlayerDraftSelection selection = new SeriesPlayerDraftSelection();
            selection.setDraft(draft);
            selection.setTeam(team);
            selection.setPlayer(player);
            selection.setDisplayNameSnapshot(player.getDisplayName());
            selection.setCategorySnapshot(categoryFor(player));
            selection.setJerseyNumberSnapshot(membership.getJerseyNumber());
            selection.setCaptain(membership.getId().equals(captainMembership.getId()));
            selection.setDrafted(false);
            result.add(selection);
        }
        return result;
    }

    private Long getNextPickTeamId(
            SeriesPlayerDraft draft,
            List<SeriesPlayerDraftSelection> selections) {
        int picksMade = (int) selections.stream()
                .filter(SeriesPlayerDraftSelection::isDrafted).count();
        long teamACount = countForTeam(selections, draft.getTeamA().getId());
        long teamBCount = countForTeam(selections, draft.getTeamB().getId());
        return SeriesPlayerDraftTurnCalculator.nextPickTeamId(
                draft.getTeamA().getId(),
                draft.getTeamB().getId(),
                draft.getFirstPickTeam().getId(),
                picksMade,
                teamACount,
                teamBCount,
                draft.getPlayersPerTeam());
    }

    private long countForTeam(
            List<SeriesPlayerDraftSelection> selections,
            Long teamId) {
        return selections.stream()
                .filter(item -> item.getTeam().getId().equals(teamId))
                .count();
    }

    private void validateTeamAndCaptain(Team team, Authentication authentication) {
        if (!Boolean.TRUE.equals(team.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, team.getName() + " is inactive.");
        }
        if (!playerDataScopeService.canAccessTeam(team.getId(), authentication)) {
            throw new AccessDeniedException("You do not have access to " + team.getName() + ".");
        }
        TeamPlayer captain = team.getCaptain();
        if (captain == null || captain.getPlayer() == null
                || !Boolean.TRUE.equals(captain.getActive())
                || !Boolean.TRUE.equals(captain.getPlayer().getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assign an active captain to " + team.getName() + " before starting the player draft.");
        }
    }

    private String categoryFor(Player player) {
        PlayerRole role = player.getRole();
        if (role == null) return "UNSPECIFIED";
        return switch (role) {
            case BATTER -> "BATSMAN";
            case BOWLER -> "BOWLER";
            case ALL_ROUNDER -> "ALL ROUNDER";
            case WICKET_KEEPER -> "WICKET KEEPER";
            case UNSPECIFIED -> "UNSPECIFIED";
        };
    }

    private int nextJerseyNumber(Team team) {
        return teamPlayerRepository.findByTeamAndActiveTrue(team).stream()
                .map(TeamPlayer::getJerseyNumber)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
    }

    private Series requireSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found."));
    }

    private Team requireTeam(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found."));
    }

    private SeriesPlayerDraft requireDraftForUpdate(Long seriesId) {
        return draftRepository.findBySeriesIdForUpdate(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Configure the player draft before making picks."));
    }

    private void ensureDraftCanChange(SeriesPlayerDraft draft) {
        if (draft.isFinalized()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "The player distribution has already been finalized.");
        }
    }
}
