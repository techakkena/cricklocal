
package com.cricklocal.controller;

import com.cricklocal.dto.CreateTeamRequest;
import com.cricklocal.dto.TeamImportResponse;
import com.cricklocal.dto.TeamResponse;
import com.cricklocal.entity.Team;
import com.cricklocal.repository.TeamRepository;
import com.cricklocal.service.TeamImportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
public class TeamController {

    private final TeamRepository teamRepository;
    private final TeamImportService teamImportService;

    public TeamController(
            TeamRepository teamRepository,
            TeamImportService teamImportService) {

        this.teamRepository = teamRepository;
        this.teamImportService = teamImportService;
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
    public List<TeamResponse> getAllTeams() {

        return teamRepository.findAll()
                .stream()
                .map(this::toTeamResponse)
                .toList();
    }

    // UPDATE TEAM
    @PutMapping("/{teamId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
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
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).DELETE)")
    public TeamResponse deactivateTeam(@PathVariable Long teamId) {

        Team team = findTeam(teamId);

        team.setActive(false);

        return toTeamResponse(teamRepository.save(team));
    }

    // ACTIVATE TEAM
    @PutMapping("/{teamId}/activate")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'TEAMS', T(com.cricklocal.entity.PermissionAction).EDIT)")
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
