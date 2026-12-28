package com.cricklocal.controller;

import com.cricklocal.dto.InningsStateResponse;
import com.cricklocal.dto.SetInningsStateRequest;
import com.cricklocal.service.InningsStateService;
import com.cricklocal.service.PlayerDataScopeService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/innings")
public class InningsStateController {

    private final InningsStateService inningsStateService;
    private final ScoreOperatorAuthorizationService operatorAuthorizationService;

    public InningsStateController(
            InningsStateService inningsStateService,
            ScoreOperatorAuthorizationService operatorAuthorizationService) {

        this.inningsStateService = inningsStateService;
        this.operatorAuthorizationService =
                operatorAuthorizationService;
    }

    @PostMapping("/{inningsId}/state")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessInnings(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).EDIT) and @playerDataScopeService.canAccessInnings(#inningsId, authentication))")
    public InningsStateResponse setState(
            @PathVariable Long inningsId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            )
            String sessionToken,
            @Valid @RequestBody SetInningsStateRequest request) {

        operatorAuthorizationService.requireSessionForInningsIfProvided(
                sessionToken,
                inningsId
        );

        return inningsStateService.setState(
                inningsId,
                request);
    }

    @GetMapping("/{inningsId}/state")
    @PreAuthorize(
        "(@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).VIEW)"
        + " and (!@playerDataScopeService.isWorkspaceScopedUser(authentication) or @playerDataScopeService.canAccessInnings(#p0, authentication)))"
        + " or @publicScoreDisplayAuthorizationService.canAccessInnings(#p0, #p1)"
        + " or @scoreOperatorAuthorizationService.canAccessInnings(#p0, #p2)"
        )
        public InningsStateResponse getState(
                @PathVariable Long inningsId,
                @RequestHeader(
                        name = "X-Public-Display-Token",
                        required = false
                ) String displayToken,
                @RequestHeader(
                        name = "X-Score-Operator-Session",
                        required = false
                ) String operatorSessionToken) {

        return inningsStateService.getState(inningsId);
    }
}