package com.cricklocal.dto;

public class PublicLivePlayerDistributionPickResponse {

    private final int pickNumber;
    private final String side;
    private final String playerName;
    private final String category;
    private final int jerseyNumber;

    public PublicLivePlayerDistributionPickResponse(
            LivePlayerDistributionPickResponse pick) {
        this.pickNumber = pick.getPickNumber();
        this.side = pick.getSide();
        this.playerName = pick.getPlayerName();
        this.category = pick.getCategory();
        this.jerseyNumber = pick.getJerseyNumber();
    }

    public int getPickNumber() { return pickNumber; }
    public String getSide() { return side; }
    public String getPlayerName() { return playerName; }
    public String getCategory() { return category; }
    public int getJerseyNumber() { return jerseyNumber; }
}
