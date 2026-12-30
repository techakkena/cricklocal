package com.cricklocal.config;

import com.cricklocal.entity.AwardPointRule;
import com.cricklocal.repository.AwardPointRuleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Component
public class AwardPointRuleInitializer implements CommandLineRunner {

    private final AwardPointRuleRepository repository;

    public AwardPointRuleInitializer(AwardPointRuleRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        List<RuleDefinition> defaults = List.of(
                new RuleDefinition("RUN_SCORED", "Run scored", "1.00", true, true, 10),
                new RuleDefinition("WICKET_TAKEN", "Wicket taken by bowler", "20.00", true, true, 20),
                new RuleDefinition("MAIDEN_OVER", "Maiden over", "8.00", true, true, 30),
                new RuleDefinition("CATCH", "Catch", "8.00", true, true, 40),
                new RuleDefinition("RUN_OUT", "Run-out", "10.00", true, true, 50),
                new RuleDefinition("STUMPING", "Stumping", "10.00", true, true, 60),
                new RuleDefinition("RUN_CONCEDED", "Run conceded by bowler", "-0.25", true, true, 70),
                new RuleDefinition("FOUR_BONUS", "Four bonus (in addition to runs)", "0.00", false, false, 80),
                new RuleDefinition("SIX_BONUS", "Six bonus (in addition to runs)", "0.00", false, false, 90),
                new RuleDefinition("DOT_BALL", "Dot ball faced", "0.00", false, false, 100),
                new RuleDefinition("FOUR_CONCEDED", "Four conceded by bowler", "0.00", false, false, 110),
                new RuleDefinition("SIX_CONCEDED", "Six conceded by bowler", "0.00", false, false, 120),
                new RuleDefinition("WIDE_CONCEDED", "Wide conceded by bowler", "0.00", false, false, 130),
                new RuleDefinition("NO_BALL_CONCEDED", "No-ball conceded by bowler", "0.00", false, false, 140)
        );

        for (RuleDefinition definition : defaults) {
            if (repository.findByRuleKey(definition.ruleKey()).isPresent()) {
                continue;
            }

            AwardPointRule rule = new AwardPointRule();
            rule.setRuleKey(definition.ruleKey());
            rule.setDisplayName(definition.displayName());
            rule.setPointsPerUnit(new BigDecimal(definition.pointsPerUnit()));
            rule.setEnabled(definition.enabled());
            rule.setMandatory(definition.mandatory());
            rule.setSortOrder(definition.sortOrder());
            repository.save(rule);
        }
    }

    private record RuleDefinition(
            String ruleKey,
            String displayName,
            String pointsPerUnit,
            boolean enabled,
            boolean mandatory,
            int sortOrder) {}
}