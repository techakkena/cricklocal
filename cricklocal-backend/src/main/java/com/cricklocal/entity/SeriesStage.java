package com.cricklocal.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "series_stages",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_series_stage_number",
            columnNames = {"series_id", "stage_number"}
        )
    }
)
public class SeriesStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "series_id", nullable = false)
    private Series series;

    @Column(name = "stage_number", nullable = false)
    private Integer stageNumber;

    @Column(nullable = false, length = 80)
    private String name;

    public Long getId() {
        return id;
    }

    public Series getSeries() {
        return series;
    }

    public void setSeries(Series series) {
        this.series = series;
    }

    public Integer getStageNumber() {
        return stageNumber;
    }

    public void setStageNumber(Integer stageNumber) {
        this.stageNumber = stageNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}