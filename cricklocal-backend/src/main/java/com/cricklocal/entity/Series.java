package com.cricklocal.entity;

import com.cricklocal.enums.SeriesStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "series")
public class Series {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    private Integer totalMatches;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeriesStatus status = SeriesStatus.PLANNED;

    @Column(nullable = false)
    private LocalDate startDate;

    private LocalDate endDate;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getTotalMatches() {
        return totalMatches;
    }

    public void setTotalMatches(Integer totalMatches) {
        this.totalMatches = totalMatches;
    }

    public SeriesStatus getStatus() {
        return status;
    }

    public void setStatus(SeriesStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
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
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "man_of_the_series_player_id")
    private Player manOfTheSeries;

    @Column(name = "man_of_the_series_reason", length = 500)
    private String manOfTheSeriesReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "man_of_the_series_finalized_by_user_id")
    private User manOfTheSeriesFinalizedBy;

    @Column(name = "man_of_the_series_finalized_at")
    private Instant manOfTheSeriesFinalizedAt;

    public Player getManOfTheSeries() { return manOfTheSeries; }
    public void setManOfTheSeries(Player player) { this.manOfTheSeries = player; }
    public String getManOfTheSeriesReason() { return manOfTheSeriesReason; }
    public void setManOfTheSeriesReason(String reason) { this.manOfTheSeriesReason = reason; }
    public User getManOfTheSeriesFinalizedBy() { return manOfTheSeriesFinalizedBy; }
    public void setManOfTheSeriesFinalizedBy(User user) { this.manOfTheSeriesFinalizedBy = user; }
    public Instant getManOfTheSeriesFinalizedAt() { return manOfTheSeriesFinalizedAt; }
    public void setManOfTheSeriesFinalizedAt(Instant instant) { this.manOfTheSeriesFinalizedAt = instant; }

}