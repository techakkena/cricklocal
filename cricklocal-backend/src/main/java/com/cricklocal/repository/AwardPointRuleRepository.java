package com.cricklocal.repository;

import com.cricklocal.entity.AwardPointRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AwardPointRuleRepository extends JpaRepository<AwardPointRule, Long> {
    Optional<AwardPointRule> findByRuleKey(String ruleKey);
    List<AwardPointRule> findAllByOrderBySortOrderAscIdAsc();
}