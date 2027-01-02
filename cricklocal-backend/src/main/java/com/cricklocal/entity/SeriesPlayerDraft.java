package com.cricklocal.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "series_player_drafts",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_series_player_draft_series",
        columnNames = "series_id"
    )
)
public class SeriesPlayerDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "series_id", nullable = false)
    private Series series;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_a_id", nullable = false)
    private Team teamA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_b_id", nullable = false)
    private Team teamB;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "first_pick_team_id", nullable = false)
    private Team firstPickTeam;

    @Column(name = "players_per_team", nullable = false)
    private Integer playersPerTeam = 15;

    @Column(nullable = false)
    private boolean finalized;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Series getSeries() { return series; }
    public void setSeries(Series series) { this.series = series; }
    public Team getTeamA() { return teamA; }
    public void setTeamA(Team teamA) { this.teamA = teamA; }
    public Team getTeamB() { return teamB; }
    public void setTeamB(Team teamB) { this.teamB = teamB; }
    public Team getFirstPickTeam() { return firstPickTeam; }
    public void setFirstPickTeam(Team firstPickTeam) { this.firstPickTeam = firstPickTeam; }
    public Integer getPlayersPerTeam() { return playersPerTeam; }
    public void setPlayersPerTeam(Integer playersPerTeam) { this.playersPerTeam = playersPerTeam; }
    public boolean isFinalized() { return finalized; }
    public void setFinalized(boolean finalized) { this.finalized = finalized; }
}
