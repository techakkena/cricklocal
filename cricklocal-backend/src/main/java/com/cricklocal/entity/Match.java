package com.cricklocal.entity;

import com.cricklocal.enums.MatchFormat;
import com.cricklocal.enums.MatchStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "series_id")
    private Series series;

    @Column
    private Integer matchNumber;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MatchFormat format;

    @Column(nullable = false)
    private Integer totalOvers;

    @Column(nullable = false)
    private Integer maxPlayersPerTeam;

    @Column(nullable = false)
    private Instant scheduledAt;

    @Column(length = 150)
    private String venue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MatchStatus status = MatchStatus.SCHEDULED;

    @Column(name = "abandonment_reason", length = 1000)
    private String abandonmentReason;

    @Column(name = "abandoned_at")
    private Instant abandonedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(length = 60)
    private String stageName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id")
    private SeriesStage stage;

    @CreatedBy
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", updatable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id")
    private Workspace workspace;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        // Snapshot the creator's workspace on the record. Later invitation
        // linking may change the user's current workspace but must not move
        // already-created records into the invited club.
        if (workspace == null && createdBy != null) {
            workspace = createdBy.getWorkspace();
        }
    }

    public Long getId() {
        return id;
    }

    public Series getSeries() {
        return series;
    }

    public void setSeries(Series series) {
        this.series = series;
    }

    public Integer getMatchNumber() {
        return matchNumber;
    }

    public void setMatchNumber(Integer matchNumber) {
        this.matchNumber = matchNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MatchFormat getFormat() {
        return format;
    }

    public void setFormat(MatchFormat format) {
        this.format = format;
    }

    public Integer getTotalOvers() {
        return totalOvers;
    }

    public void setTotalOvers(Integer totalOvers) {
        this.totalOvers = totalOvers;
    }

    public Integer getMaxPlayersPerTeam() {
        return maxPlayersPerTeam;
    }

    public void setMaxPlayersPerTeam(Integer maxPlayersPerTeam) {
        this.maxPlayersPerTeam = maxPlayersPerTeam;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(Instant scheduledAt) {
        this.scheduledAt = scheduledAt;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public String getAbandonmentReason() {
        return abandonmentReason;
    }

    public void setAbandonmentReason(String abandonmentReason) {
        this.abandonmentReason = abandonmentReason;
    }

    public Instant getAbandonedAt() {
        return abandonedAt;
    }

    public void setAbandonedAt(Instant abandonedAt) {
        this.abandonedAt = abandonedAt;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public Workspace getWorkspace() {
        return workspace;
    }

    public void setWorkspace(Workspace workspace) {
        this.workspace = workspace;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getStageName() {
        return stageName;
    }

    public void setStageName(String stageName) {
        this.stageName = stageName;
    }

    public SeriesStage getStage() {
        return stage;
    }

    public void setStage(SeriesStage stage) {
        this.stage = stage;
    }
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "man_of_the_match_player_id")
    private Player manOfTheMatch;

    @Column(name = "man_of_the_match_reason", length = 500)
    private String manOfTheMatchReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "man_of_the_match_finalized_by_user_id")
    private User manOfTheMatchFinalizedBy;

    @Column(name = "man_of_the_match_finalized_at")
    private Instant manOfTheMatchFinalizedAt;

    public Player getManOfTheMatch() { return manOfTheMatch; }
    public void setManOfTheMatch(Player player) { this.manOfTheMatch = player; }
    public String getManOfTheMatchReason() { return manOfTheMatchReason; }
    public void setManOfTheMatchReason(String reason) { this.manOfTheMatchReason = reason; }
    public User getManOfTheMatchFinalizedBy() { return manOfTheMatchFinalizedBy; }
    public void setManOfTheMatchFinalizedBy(User user) { this.manOfTheMatchFinalizedBy = user; }
    public Instant getManOfTheMatchFinalizedAt() { return manOfTheMatchFinalizedAt; }
    public void setManOfTheMatchFinalizedAt(Instant instant) { this.manOfTheMatchFinalizedAt = instant; }

}