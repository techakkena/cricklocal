package com.cricklocal.dto;

public class PublicLivePlayerDistributionPlayerResponse {

    private final String playerName;
    private final String category;

    public PublicLivePlayerDistributionPlayerResponse(
            LivePlayerDistributionRemainingPlayerRequest player) {
        this.playerName = player.getPlayerName();
        this.category = player.getCategory();
    }

    public String getPlayerName() { return playerName; }
    public String getCategory() { return category; }
}
