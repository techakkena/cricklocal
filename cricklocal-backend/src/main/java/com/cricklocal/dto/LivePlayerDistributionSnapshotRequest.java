package com.cricklocal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

public class LivePlayerDistributionSnapshotRequest {

    @Min(1)
    private Long seriesId;

    @Min(1)
    private Long teamAId;

    @Min(1)
    private Long teamBId;

    @Min(1)
    private Long captainAId;

    @Min(1)
    private Long captainBId;

    @Size(max = 120)
    private String seriesName = "";

    @Size(max = 120)
    private String teamAName = "";

    @Size(max = 120)
    private String teamBName = "";

    @Size(max = 120)
    private String captainAName = "";

    @Size(max = 120)
    private String captainBName = "";

    @Size(max = 1)
    private String firstPickSide = "A";

    @Size(max = 1)
    private String nextPickSide = "A";

    @Size(max = 40)
    private String status = "LIVE";

    @Size(max = 20)
    private String playerListView = "UNREGISTERED";

    @Min(0)
    private Integer totalPlayerCount = 0;

    @NotNull
    @Size(max = 200)
    @Valid
    private List<LivePlayerDistributionPickResponse> picks = new ArrayList<>();

    @NotNull
    @Size(max = 500)
    @Valid
    private List<LivePlayerDistributionRemainingPlayerRequest> remainingPlayers = new ArrayList<>();

    @NotNull
    @Size(max = 500)
    @Valid
    private List<LivePlayerDistributionTeamPlayerRequest> teamAPlayers = new ArrayList<>();

    @NotNull
    @Size(max = 500)
    @Valid
    private List<LivePlayerDistributionTeamPlayerRequest> teamBPlayers = new ArrayList<>();

    public Long getSeriesId() { return seriesId; }
    public void setSeriesId(Long seriesId) { this.seriesId = seriesId; }
    public Long getTeamAId() { return teamAId; }
    public void setTeamAId(Long teamAId) { this.teamAId = teamAId; }
    public Long getTeamBId() { return teamBId; }
    public void setTeamBId(Long teamBId) { this.teamBId = teamBId; }
    public Long getCaptainAId() { return captainAId; }
    public void setCaptainAId(Long captainAId) { this.captainAId = captainAId; }
    public Long getCaptainBId() { return captainBId; }
    public void setCaptainBId(Long captainBId) { this.captainBId = captainBId; }
    public String getSeriesName() { return seriesName; }
    public void setSeriesName(String seriesName) { this.seriesName = seriesName; }
    public String getTeamAName() { return teamAName; }
    public void setTeamAName(String teamAName) { this.teamAName = teamAName; }
    public String getTeamBName() { return teamBName; }
    public void setTeamBName(String teamBName) { this.teamBName = teamBName; }
    public String getCaptainAName() { return captainAName; }
    public void setCaptainAName(String captainAName) { this.captainAName = captainAName; }
    public String getCaptainBName() { return captainBName; }
    public void setCaptainBName(String captainBName) { this.captainBName = captainBName; }
    public String getFirstPickSide() { return firstPickSide; }
    public void setFirstPickSide(String firstPickSide) { this.firstPickSide = firstPickSide; }
    public String getNextPickSide() { return nextPickSide; }
    public void setNextPickSide(String nextPickSide) { this.nextPickSide = nextPickSide; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPlayerListView() { return playerListView; }
    public void setPlayerListView(String playerListView) { this.playerListView = playerListView; }
    public Integer getTotalPlayerCount() { return totalPlayerCount; }
    public void setTotalPlayerCount(Integer totalPlayerCount) { this.totalPlayerCount = totalPlayerCount; }
    public List<LivePlayerDistributionPickResponse> getPicks() { return picks; }
    public void setPicks(List<LivePlayerDistributionPickResponse> picks) { this.picks = picks; }
    public List<LivePlayerDistributionRemainingPlayerRequest> getRemainingPlayers() { return remainingPlayers; }
    public void setRemainingPlayers(List<LivePlayerDistributionRemainingPlayerRequest> remainingPlayers) { this.remainingPlayers = remainingPlayers; }
    public List<LivePlayerDistributionTeamPlayerRequest> getTeamAPlayers() { return teamAPlayers; }
    public void setTeamAPlayers(List<LivePlayerDistributionTeamPlayerRequest> teamAPlayers) { this.teamAPlayers = teamAPlayers; }
    public List<LivePlayerDistributionTeamPlayerRequest> getTeamBPlayers() { return teamBPlayers; }
    public void setTeamBPlayers(List<LivePlayerDistributionTeamPlayerRequest> teamBPlayers) { this.teamBPlayers = teamBPlayers; }
}
