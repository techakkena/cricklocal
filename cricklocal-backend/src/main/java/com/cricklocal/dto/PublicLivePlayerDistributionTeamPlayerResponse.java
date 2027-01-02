package com.cricklocal.dto;

public class PublicLivePlayerDistributionTeamPlayerResponse {

    private final String playerName;
    private final String category;
    private final int jerseyNumber;
    private final boolean captain;

    public PublicLivePlayerDistributionTeamPlayerResponse(
            LivePlayerDistributionTeamPlayerRequest player) {
        this.playerName = player.getPlayerName();
        this.category = player.getCategory();
        this.jerseyNumber = player.getJerseyNumber();
        this.captain = player.isCaptain();
    }

    public String getPlayerName() { return playerName; }
    public String getCategory() { return category; }
    public int getJerseyNumber() { return jerseyNumber; }
    public boolean isCaptain() { return captain; }
}
