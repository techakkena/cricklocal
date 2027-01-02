package com.cricklocal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class LivePlayerDistributionTeamPlayerRequest {

    @NotNull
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

    private boolean captain;

    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getJerseyNumber() { return jerseyNumber; }
    public void setJerseyNumber(int jerseyNumber) { this.jerseyNumber = jerseyNumber; }
    public boolean isCaptain() { return captain; }
    public void setCaptain(boolean captain) { this.captain = captain; }
}
