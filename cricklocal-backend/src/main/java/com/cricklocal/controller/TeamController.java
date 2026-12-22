
package com.cricklocal.controller;

import com.cricklocal.dto.CreateTeamRequest;
import com.cricklocal.dto.TeamImportResponse;
import com.cricklocal.dto.TeamResponse;
import com.cricklocal.entity.Team;
import com.cricklocal.entity.TeamPlayer;
import com.cricklocal.enums.MatchStatus;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.repository.TeamPlayerRepository;
import com.cricklocal.service.TeamImportService;
import com.cricklocal.service.PlayerDataScopeService;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.Instant;

@RestController
@RequestMapping("/api/teams")
public class TeamController {

    private final TeamRepository teamRepository;
    private final TeamImportService teamImportService;
    private final TeamPlayerRepository teamPlayerRepository;
    private final PlayerDataScopeService playerDataScopeService;

    public TeamController(
            TeamRepository teamRepository,
            TeamImportService teamImportService,
            TeamPlayerRepository teamPlayerRepository,
            PlayerDataScopeService playerDataScopeService) {

        this.teamRepository = teamRepository;
        this.teamImportService = teamImportService;
        this.teamPlayerRepository = teamPlayerRepository;
        this.playerDataScopeService = playerDataScopeService;
    }

    // CREATE TEAM
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).CREATE)")
    public TeamResponse createTeam(
            @Valid @RequestBody CreateTeamRequest request) {

        String name = request.getName().trim();
        String shortName = request.getShortName().trim();

        validateUniqueFields(name, shortName, null);

        Team team = new Team();

        team.setName(name);
        team.setShortName(shortName);
        team.setCity(normalizeCity(request.getCity()));

        return toTeamResponse(teamRepository.save(team));
    }

    // VIEW ALL TEAMS
    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).VIEW)")
    public List<TeamResponse> getAllTeams(Authentication authentication) {

        if (playerDataScopeService.isWorkspaceScopedUser(authentication)) {
            return teamRepository.findAllById(
                            playerDataScopeService.getAccessibleTeamIds(authentication))
                    .stream()
                    .map(this::toTeamResponse)
                    .toList();
        }

        return teamRepository.findAll()
                .stream()
                .map(this::toTeamResponse)
                .toList();
    }

    // UPDATE TEAM
    @PutMapping("/{teamId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public TeamResponse updateTeam(
            @PathVariable Long teamId,
            @Valid @RequestBody CreateTeamRequest request) {

        Team team = findTeam(teamId);

        String name = request.getName().trim();
        String shortName = request.getShortName().trim();

        validateUniqueFields(name, shortName, teamId);

        team.setName(name);
        team.setShortName(shortName);
        team.setCity(normalizeCity(request.getCity()));

        return toTeamResponse(teamRepository.save(team));
    }

    // SOFT DELETE / DEACTIVATE TEAM
    @DeleteMapping("/{teamId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    @Transactional
    public TeamResponse deactivateTeam(@PathVariable Long teamId) {

        Team team = findTeam(teamId);

        Instant releasedAt = Instant.now();

        List<TeamPlayer> activeRoster =
                teamPlayerRepository.findByTeamAndActiveTrue(team);

        // Do not release players who have scheduled or live fixtures.
        for (TeamPlayer teamPlayer : activeRoster) {

            var openMatches =
                    teamPlayerRepository.findOpenMatchesForPlayer(
                            teamPlayer.getPlayer(),
                            List.of(
                                    MatchStatus.SCHEDULED,
                                    MatchStatus.LIVE
                            )
                    );

            if (!openMatches.isEmpty()) {

                var match = openMatches.get(0);

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot deactivate team " + team.getName()
                                + " because player "
                                + teamPlayer.getPlayer().getDisplayName()
                                + " has a " + match.getStatus()
                                + " match: " + match.getName()
                                + ". Complete, abandon, or cancel the fixture first."
                );
            }
        }

        // Release roster only after all fixture checks pass.
        activeRoster.forEach(teamPlayer -> {
            teamPlayer.setActive(false);
            teamPlayer.setLeftAt(releasedAt);
        });

        team.setCaptain(null);
        team.setActive(false);

        teamPlayerRepository.saveAll(activeRoster);

        return toTeamResponse(teamRepository.save(team));
    }
    
    // ACTIVATE TEAM
    @PutMapping("/{teamId}/activate")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessTeam(#teamId, authentication)")
    public TeamResponse activateTeam(@PathVariable Long teamId) {

        Team team = findTeam(teamId);

        team.setActive(true);

        return toTeamResponse(teamRepository.save(team));
    }

    // VALIDATE EXCEL IMPORT
    @PostMapping("/import/validate")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).CREATE)")
    public TeamImportResponse validateTeamImport(
            @RequestParam("file") MultipartFile file) {

        return teamImportService.validateExcel(file);
    }

    // IMPORT TEAMS
    @PostMapping("/import")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).CREATE)")
    public TeamImportResponse importTeams(
            @RequestParam("file") MultipartFile file) {

        return teamImportService.importExcel(file);
    }

    private Team findTeam(Long teamId) {

        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Team not found: " + teamId
                ));
    }

    private void validateUniqueFields(
            String name,
            String shortName,
            Long excludedTeamId) {

        boolean nameExists = excludedTeamId == null
                ? teamRepository.existsByNameIgnoreCase(name)
                : teamRepository.existsByNameIgnoreCaseAndIdNot(
                        name, excludedTeamId);

        if (nameExists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A team with this name already exists."
            );
        }

        boolean shortNameExists = excludedTeamId == null
                ? teamRepository.existsByShortNameIgnoreCase(shortName)
                : teamRepository.existsByShortNameIgnoreCaseAndIdNot(
                        shortName, excludedTeamId);

        if (shortNameExists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A team with this short name already exists."
            );
        }
    }

    private String normalizeCity(String city) {

        if (city == null || city.isBlank()) {
            return null;
        }

        return city.trim();
    }

    private TeamResponse toTeamResponse(Team team) {

        TeamResponse response = new TeamResponse();

        response.setId(team.getId());
        response.setName(team.getName());
        response.setShortName(team.getShortName());
        response.setCity(team.getCity());
        response.setActive(team.getActive());
        response.setCreatedAt(team.getCreatedAt());

        return response;
    }
}
