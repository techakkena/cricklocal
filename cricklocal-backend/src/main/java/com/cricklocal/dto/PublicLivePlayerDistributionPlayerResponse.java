package com.cricklocal.dto;

import java.util.List;

public class PublicLivePlayerDistributionPlayerResponse {

    private final String playerName;
    private final String category;
    private final Integer jerseyNumber;
    private final List<String> teamNames;

    public PublicLivePlayerDistributionPlayerResponse(
            LivePlayerDistributionRemainingPlayerRequest player) {
        this.playerName = player.getPlayerName();
        this.category = player.getCategory();
        this.jerseyNumber = player.getJerseyNumber();
        this.teamNames = List.copyOf(
                player.getTeamNames() == null ? List.of() : player.getTeamNames());
    }

    public String getPlayerName() { return playerName; }
    public String getCategory() { return category; }
    public Integer getJerseyNumber() { return jerseyNumber; }
    public List<String> getTeamNames() { return teamNames; }
}
