package com.cricklocal.dto;

import java.time.Instant;
import java.util.List;

public class PublicLivePlayerDistributionResponse {

    private final String seriesName;
    private final String teamAName;
    private final String teamBName;
    private final String captainAName;
    private final String captainBName;
    private final String firstPickSide;
    private final String nextPickSide;
    private final String status;
    private final String playerListView;
    private final int totalPlayerCount;
    private final List<PublicLivePlayerDistributionTeamPlayerResponse> teamAPlayers;
    private final List<PublicLivePlayerDistributionTeamPlayerResponse> teamBPlayers;
    private final List<PublicLivePlayerDistributionPlayerResponse> remainingPlayers;
    private final Instant updatedAt;

    public PublicLivePlayerDistributionResponse(
            LivePlayerDistributionSnapshotRequest snapshot,
            Instant updatedAt) {
        this.seriesName = snapshot.getSeriesName();
        this.teamAName = snapshot.getTeamAName();
        this.teamBName = snapshot.getTeamBName();
        this.captainAName = snapshot.getCaptainAName();
        this.captainBName = snapshot.getCaptainBName();
        this.firstPickSide = snapshot.getFirstPickSide();
        this.nextPickSide = snapshot.getNextPickSide();
        this.status = snapshot.getStatus();
        this.playerListView = "ALL".equals(snapshot.getPlayerListView())
                ? "ALL"
                : "UNREGISTERED";
        this.totalPlayerCount = snapshot.getTotalPlayerCount() == null
                ? 0
                : Math.max(0, snapshot.getTotalPlayerCount());
        this.teamAPlayers = snapshot.getTeamAPlayers().stream()
                .map(PublicLivePlayerDistributionTeamPlayerResponse::new)
                .toList();
        this.teamBPlayers = snapshot.getTeamBPlayers().stream()
                .map(PublicLivePlayerDistributionTeamPlayerResponse::new)
                .toList();
        this.remainingPlayers = snapshot.getRemainingPlayers().stream()
                .map(PublicLivePlayerDistributionPlayerResponse::new)
                .toList();
        this.updatedAt = updatedAt;
    }

    public String getSeriesName() { return seriesName; }
    public String getTeamAName() { return teamAName; }
    public String getTeamBName() { return teamBName; }
    public String getCaptainAName() { return captainAName; }
    public String getCaptainBName() { return captainBName; }
    public String getFirstPickSide() { return firstPickSide; }
    public String getNextPickSide() { return nextPickSide; }
    public String getStatus() { return status; }
    public String getPlayerListView() { return playerListView; }
    public int getTotalPlayerCount() { return totalPlayerCount; }
    public List<PublicLivePlayerDistributionTeamPlayerResponse> getTeamAPlayers() { return teamAPlayers; }
    public List<PublicLivePlayerDistributionTeamPlayerResponse> getTeamBPlayers() { return teamBPlayers; }
    public List<PublicLivePlayerDistributionPlayerResponse> getRemainingPlayers() { return remainingPlayers; }
    public Instant getUpdatedAt() { return updatedAt; }
}
