package com.cricklocal.dto;

import java.math.BigDecimal;

public record AwardPointRuleResponse(
        Long id,
        String ruleKey,
        String displayName,
        BigDecimal pointsPerUnit,
        Boolean enabled,
        Boolean mandatory,
        Integer sortOrder
) {}