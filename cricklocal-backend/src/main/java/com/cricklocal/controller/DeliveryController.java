package com.cricklocal.controller;

import com.cricklocal.dto.DeliveryResponse;
import com.cricklocal.dto.RecordDeliveryRequest;
import com.cricklocal.dto.RetireHurtRequest;
import com.cricklocal.service.DeliveryService;
import com.cricklocal.service.ScoreOperatorAuthorizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/innings")
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final ScoreOperatorAuthorizationService operatorAuthorizationService;

    public DeliveryController(
            DeliveryService deliveryService,
            ScoreOperatorAuthorizationService operatorAuthorizationService) {

        this.deliveryService = deliveryService;
        this.operatorAuthorizationService =
                operatorAuthorizationService;
    }

    @PostMapping("/{inningsId}/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessInnings(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).CREATE) and @playerDataScopeService.canAccessInnings(#inningsId, authentication))")
    public DeliveryResponse recordDelivery(
            @PathVariable Long inningsId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            )
            String sessionToken,
            @Valid @RequestBody RecordDeliveryRequest request) {

        /*
         * A valid operator session is a separate match-scoped credential.
         * Authenticated app users continue to use their normal permissions.
         */
        operatorAuthorizationService.requireSessionForInningsIfProvided(
                sessionToken,
                inningsId
        );

        return deliveryService.recordDelivery(
                inningsId,
                request);
    }

    @PostMapping("/{inningsId}/retired-hurt")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessInnings(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).CREATE) and @playerDataScopeService.canAccessInnings(#inningsId, authentication))")
    public void retireHurt(
            @PathVariable Long inningsId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            )
            String sessionToken,
            @Valid @RequestBody RetireHurtRequest request) {

        operatorAuthorizationService.requireSessionForInningsIfProvided(
                sessionToken,
                inningsId
        );

        deliveryService.retireHurt(
                inningsId,
                request.getRetiredPlayerId(),
                request.getReplacementPlayerId()
        );
    }

    @GetMapping("/{inningsId}/deliveries")
    @PreAuthorize(
        "((@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).VIEW)"
        + " or @permissionAuthorizationService.isAllowed(authentication, 'SCORECARDS', T(com.cricklocal.entity.PermissionAction).VIEW))"
        + " and (!@playerDataScopeService.isWorkspaceScopedUser(authentication) or @playerDataScopeService.canAccessInnings(#p0, authentication)))"
        + " or @publicScoreDisplayAuthorizationService.canAccessInnings(#p0, #p1)"
        + " or @scoreOperatorAuthorizationService.canAccessInnings(#p0, #p2)"
        )
        public List<DeliveryResponse> getDeliveries(
                @PathVariable Long inningsId,
                @RequestHeader(
                        name = "X-Public-Display-Token",
                        required = false
                ) String displayToken,
                @RequestHeader(
                        name = "X-Score-Operator-Session",
                        required = false
                ) String operatorSessionToken) {

        return deliveryService.getDeliveries(inningsId);
    }

    @PostMapping("/{inningsId}/deliveries/undo")
    @PreAuthorize("@scoreOperatorAuthorizationService.canAccessInnings(#p0, #p1) or (@permissionAuthorizationService.isAllowed(authentication, 'LIVE_SCORING', T(com.cricklocal.entity.PermissionAction).DELETE) and @playerDataScopeService.canAccessInnings(#inningsId, authentication))")
    public void undoLastDelivery(
            @PathVariable Long inningsId,
            @RequestHeader(
                    name = "X-Score-Operator-Session",
                    required = false
            )
            String sessionToken) {

        /*
         * Undo is treated as a DELETE-style live-scoring action.
         * The existing operator-session authorization remains
         * mandatory.
         */
        operatorAuthorizationService.requireSessionForInningsIfProvided(
                sessionToken,
                inningsId
        );

        deliveryService.undoLastDelivery(inningsId);
    }
}