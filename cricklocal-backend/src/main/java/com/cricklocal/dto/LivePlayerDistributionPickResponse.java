package com.cricklocal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LivePlayerDistributionPickResponse {

    @Min(1)
    private int pickNumber;

    @NotBlank
    @Size(max = 1)
    private String side;

    @Min(1)
    private Long teamId;

    @Min(1)
    private Long playerId;

    @NotBlank
    @Size(max = 120)
    private String playerName;

    @NotBlank
    @Size(max = 40)
    private String category;

    @Min(0)
    private int jerseyNumber;

    public LivePlayerDistributionPickResponse() {}

    public int getPickNumber() { return pickNumber; }
    public void setPickNumber(int pickNumber) { this.pickNumber = pickNumber; }
    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }
    public Long getTeamId() { return teamId; }
    public void setTeamId(Long teamId) { this.teamId = teamId; }
    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getJerseyNumber() { return jerseyNumber; }
    public void setJerseyNumber(int jerseyNumber) { this.jerseyNumber = jerseyNumber; }
}
