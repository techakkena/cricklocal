package com.cricklocal.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "series_teams",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_series_team",
            columnNames = {"series_id", "team_id"}
        ),
        @UniqueConstraint(
            name = "uk_series_draw_number",
            columnNames = {"series_id", "draw_number"}
        )
    }
)
public class SeriesTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "series_id", nullable = false)
    private Series series;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(name = "draw_number")
    private Integer drawNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entry_stage_id")
    private SeriesStage entryStage;

    public Long getId() {
        return id;
    }

    public Series getSeries() {
        return series;
    }

    public void setSeries(Series series) {
        this.series = series;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public Integer getDrawNumber() {
        return drawNumber;
    }

    public void setDrawNumber(Integer drawNumber) {
        this.drawNumber = drawNumber;
    }

    public SeriesStage getEntryStage() {
        return entryStage;
    }

    public void setEntryStage(SeriesStage entryStage) {
        this.entryStage = entryStage;
    }
}