package com.cricklocal.service;

import com.cricklocal.dto.AwardPointRuleResponse;
import com.cricklocal.dto.AwardPointRuleUpdateRequest;
import com.cricklocal.entity.AwardPointRule;
import com.cricklocal.repository.AwardPointRuleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AwardPointRuleServiceTest {

    @Mock
    private AwardPointRuleRepository repository;

    @InjectMocks
    private AwardPointRuleService service;

    @Test
    void mandatoryCriteriaCannotBeDisabled() {
        AwardPointRule mandatory = rule("RUN_SCORED", "1.00", true, true);
        when(repository.findByRuleKey("RUN_SCORED")).thenReturn(Optional.of(mandatory));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateRules(List.of(
                        new AwardPointRuleUpdateRequest("RUN_SCORED", new BigDecimal("2.00"), false))));

        verify(repository, never()).save(any(AwardPointRule.class));
    }

    @Test
    void superAdminChangesOptionalRuleWeightAndEnablesIt() {
        AwardPointRule optional = rule("FOUR_BONUS", "0.00", false, false);
        when(repository.findByRuleKey("FOUR_BONUS")).thenReturn(Optional.of(optional));
        when(repository.findAllByOrderBySortOrderAscIdAsc()).thenReturn(List.of(optional));

        List<AwardPointRuleResponse> updated = service.updateRules(List.of(
                new AwardPointRuleUpdateRequest("FOUR_BONUS", new BigDecimal("1.50"), true)));

        assertEquals(1, updated.size());
        assertEquals(0, optional.getPointsPerUnit().compareTo(new BigDecimal("1.5000")));
        assertTrue(optional.getEnabled());
        verify(repository).save(optional);
    }

    private AwardPointRule rule(String key, String points, boolean enabled, boolean mandatory) {
        AwardPointRule rule = new AwardPointRule();
        rule.setRuleKey(key);
        rule.setDisplayName(key);
        rule.setPointsPerUnit(new BigDecimal(points));
        rule.setEnabled(enabled);
        rule.setMandatory(mandatory);
        rule.setSortOrder(1);
        return rule;
    }
}