package com.cricklocal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class LivePlayerDistributionRemainingPlayerRequest {

    @NotNull
    @Min(1)
    private Long playerId;

    @NotBlank
    @Size(max = 120)
    private String playerName;

    @NotBlank
    @Size(max = 40)
    private String category;

    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
