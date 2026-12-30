package com.cricklocal.service;

import com.cricklocal.dto.AwardPointRuleResponse;
import com.cricklocal.dto.AwardPointRuleUpdateRequest;
import com.cricklocal.entity.AwardPointRule;
import com.cricklocal.exception.ResourceNotFoundException;
import com.cricklocal.repository.AwardPointRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AwardPointRuleService {

    private static final BigDecimal MAX_ABSOLUTE_POINTS = new BigDecimal("100000.0000");

    private final AwardPointRuleRepository repository;

    public AwardPointRuleService(AwardPointRuleRepository repository) {
        this.repository = repository;
    }

    public List<AwardPointRuleResponse> getRules() {
        return repository.findAllByOrderBySortOrderAscIdAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<AwardPointRuleResponse> updateRules(List<AwardPointRuleUpdateRequest> requests) {
        if (requests == null) {
            throw new IllegalArgumentException("Rule changes are required");
        }

        Set<String> seenKeys = new HashSet<>();
        for (AwardPointRuleUpdateRequest request : requests) {
            if (request == null || request.ruleKey() == null || request.ruleKey().isBlank()) {
                throw new IllegalArgumentException("Each rule must have a rule key");
            }
            if (!seenKeys.add(request.ruleKey())) {
                throw new IllegalArgumentException("Duplicate award rule: " + request.ruleKey());
            }
            if (request.pointsPerUnit() == null) {
                throw new IllegalArgumentException("Points are required for " + request.ruleKey());
            }
            if (request.pointsPerUnit().abs().compareTo(MAX_ABSOLUTE_POINTS) > 0) {
                throw new IllegalArgumentException("Points must be between -100000 and 100000");
            }

            AwardPointRule rule = repository.findByRuleKey(request.ruleKey())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Award rule not found: " + request.ruleKey()));

            if (Boolean.TRUE.equals(rule.getMandatory()) && !request.enabled()) {
                throw new IllegalArgumentException(
                        "Mandatory award criteria cannot be disabled: " + rule.getDisplayName());
            }

            rule.setPointsPerUnit(request.pointsPerUnit().setScale(4, RoundingMode.HALF_UP));
            rule.setEnabled(request.enabled());
            repository.save(rule);
        }

        return getRules();
    }

    private AwardPointRuleResponse toResponse(AwardPointRule rule) {
        return new AwardPointRuleResponse(
                rule.getId(),
                rule.getRuleKey(),
                rule.getDisplayName(),
                rule.getPointsPerUnit(),
                rule.getEnabled(),
                rule.getMandatory(),
                rule.getSortOrder());
    }
}