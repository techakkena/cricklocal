package com.cricklocal.controller;

import com.cricklocal.dto.InningsResponse;
import com.cricklocal.dto.StartInningsRequest;
import com.cricklocal.service.InningsService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class InningsController {

    private final InningsService inningsService;
    private final ScoreOperatorAuthorizationService scoreOperatorAuthorizationService;

    public InningsController(
            InningsService inningsService,
            ScoreOperatorAuthorizationService scoreOperatorAuthorizationService) {
        this.inningsService = inningsService;
        this.scoreOperatorAuthorizationService = scoreOperatorAuthorizationService;
    }

    @PostMapping("/{matchId}/innings")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessMatch(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).CREATE) and @playerDataScopeService.canAccessMatch(#matchId, authentication))")
    public InningsResponse startInnings(
            @PathVariable Long matchId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            ) String operatorSessionToken,
            @Valid @RequestBody StartInningsRequest request) {

        scoreOperatorAuthorizationService.requireSessionForMatchIfProvided(
                operatorSessionToken,
                matchId
        );

        return inningsService.startInnings(
                matchId,
                request
        );
    }

    @GetMapping("/{matchId}/innings")
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessMatch(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessMatch(#matchId, authentication))")
    public List<InningsResponse> getMatchInnings(
            @PathVariable Long matchId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            ) String operatorSessionToken) {

        return inningsService.getMatchInnings(matchId);
    }

    @GetMapping("/innings/{inningsId}")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).VIEW) and @playerDataScopeService.canAccessInnings(#inningsId, authentication)")
    public InningsResponse getInningsById(
            @PathVariable Long inningsId) {

        return inningsService.getInningsById(inningsId);
    }

    @PostMapping("/innings/{inningsId}/declare")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessInnings(#inningsId, authentication)")
    public InningsResponse declareInnings(
            @PathVariable Long inningsId) {

        return inningsService.declareInnings(inningsId);
    }

    @PostMapping("/innings/{inningsId}/abandon")
    @PreAuthorize("@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessInnings(#inningsId, authentication)")
    public InningsResponse abandonInnings(
            @PathVariable Long inningsId) {

        return inningsService.abandonInnings(inningsId);
    }
}