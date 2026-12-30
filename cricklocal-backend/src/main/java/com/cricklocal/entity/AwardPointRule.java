package com.cricklocal.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(
        name = "award_point_rules",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_award_point_rule_key",
                columnNames = "rule_key"))
public class AwardPointRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_key", nullable = false, unique = true, length = 80)
    private String ruleKey;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "points_per_unit", nullable = false, precision = 10, scale = 4)
    private BigDecimal pointsPerUnit;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    @Column(name = "mandatory", nullable = false)
    private Boolean mandatory = false;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    public Long getId() { return id; }
    public String getRuleKey() { return ruleKey; }
    public void setRuleKey(String ruleKey) { this.ruleKey = ruleKey; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public BigDecimal getPointsPerUnit() { return pointsPerUnit; }
    public void setPointsPerUnit(BigDecimal pointsPerUnit) { this.pointsPerUnit = pointsPerUnit; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Boolean getMandatory() { return mandatory; }
    public void setMandatory(Boolean mandatory) { this.mandatory = mandatory; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}