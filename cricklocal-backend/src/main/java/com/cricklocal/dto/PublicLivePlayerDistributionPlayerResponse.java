package com.cricklocal.dto;

import java.util.List;

public class PublicLivePlayerDistributionPlayerResponse {

    private final String playerName;
    private final String category;
    private final List<String> teamNames;

    public PublicLivePlayerDistributionPlayerResponse(
            LivePlayerDistributionRemainingPlayerRequest player) {
        this.playerName = player.getPlayerName();
        this.category = player.getCategory();
        this.teamNames = List.copyOf(
                player.getTeamNames() == null ? List.of() : player.getTeamNames());
    }

    public String getPlayerName() { return playerName; }
    public String getCategory() { return category; }
    public List<String> getTeamNames() { return teamNames; }
}
