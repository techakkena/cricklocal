package com.cricklocal.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "series_player_draft_selections",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_series_draft_selection_player",
            columnNames = {"draft_id", "player_id"}
        ),
        @UniqueConstraint(
            name = "uk_series_draft_selection_pick",
            columnNames = {"draft_id", "pick_number"}
        )
    }
)
public class SeriesPlayerDraftSelection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "draft_id", nullable = false)
    private SeriesPlayerDraft draft;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Column(name = "display_name_snapshot", nullable = false, length = 120)
    private String displayNameSnapshot;

    @Column(name = "category_snapshot", nullable = false, length = 40)
    private String categorySnapshot;

    @Column(name = "jersey_number_snapshot")
    private Integer jerseyNumberSnapshot;

    @Column(nullable = false)
    private boolean captain;

    @Column(nullable = false)
    private boolean drafted;

    @Column(name = "pick_number")
    private Integer pickNumber;

    @Column(name = "picked_at")
    private Instant pickedAt;

    public Long getId() { return id; }
    public SeriesPlayerDraft getDraft() { return draft; }
    public void setDraft(SeriesPlayerDraft draft) { this.draft = draft; }
    public Team getTeam() { return team; }
    public void setTeam(Team team) { this.team = team; }
    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }
    public String getDisplayNameSnapshot() { return displayNameSnapshot; }
    public void setDisplayNameSnapshot(String displayNameSnapshot) { this.displayNameSnapshot = displayNameSnapshot; }
    public String getCategorySnapshot() { return categorySnapshot; }
    public void setCategorySnapshot(String categorySnapshot) { this.categorySnapshot = categorySnapshot; }
    public Integer getJerseyNumberSnapshot() { return jerseyNumberSnapshot; }
    public void setJerseyNumberSnapshot(Integer jerseyNumberSnapshot) { this.jerseyNumberSnapshot = jerseyNumberSnapshot; }
    public boolean isCaptain() { return captain; }
    public void setCaptain(boolean captain) { this.captain = captain; }
    public boolean isDrafted() { return drafted; }
    public void setDrafted(boolean drafted) { this.drafted = drafted; }
    public Integer getPickNumber() { return pickNumber; }
    public void setPickNumber(Integer pickNumber) { this.pickNumber = pickNumber; }
    public Instant getPickedAt() { return pickedAt; }
    public void setPickedAt(Instant pickedAt) { this.pickedAt = pickedAt; }
}
