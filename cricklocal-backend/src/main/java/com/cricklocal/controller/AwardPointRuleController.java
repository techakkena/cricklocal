package com.cricklocal.controller;

import com.cricklocal.dto.AwardPointRuleResponse;
import com.cricklocal.dto.AwardPointRuleUpdateRequest;
import com.cricklocal.service.AwardPointRuleService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/awards/points-rules")
public class AwardPointRuleController {

    private final AwardPointRuleService service;

    public AwardPointRuleController(AwardPointRuleService service) {
        this.service = service;
    }

    // All authenticated users can view the active scoring policy.
    @GetMapping
    public List<AwardPointRuleResponse> getRules() {
        return service.getRules();
    }

    // Only Super Admin may change global award calculation rules.
    @PutMapping
    @PreAuthorize("@permissionAuthorizationService.isSuperAdmin(authentication)")
    public List<AwardPointRuleResponse> updateRules(
            @Valid @RequestBody List<@Valid AwardPointRuleUpdateRequest> requests) {
        return service.updateRules(requests);
    }
}