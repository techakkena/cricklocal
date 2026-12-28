package com.cricklocal.dto;

import com.cricklocal.enums.MatchResultType;
import com.cricklocal.enums.MatchStatus;

import java.time.Instant;
import java.util.List;

public class SeriesMatchResponse {

    private Long id;
    private Integer matchNumber;
    private String name;
    private Instant scheduledAt;
    private String venue;
    private MatchStatus status;
    private List<MatchTeamResponse> teams;
    private MatchResultType resultType;
    private Long winningTeamId;
    private String winningTeamName;
    private String resultText;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getMatchNumber() {
        return matchNumber;
    }

    public void setMatchNumber(Integer matchNumber) {
        this.matchNumber = matchNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(Instant scheduledAt) {
        this.scheduledAt = scheduledAt;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public List<MatchTeamResponse> getTeams() {
        return teams;
    }

    public void setTeams(List<MatchTeamResponse> teams) {
        this.teams = teams;
    }

    public MatchResultType getResultType() {
        return resultType;
    }

    public void setResultType(MatchResultType resultType) {
        this.resultType = resultType;
    }

    public Long getWinningTeamId() {
        return winningTeamId;
    }

    public void setWinningTeamId(Long winningTeamId) {
        this.winningTeamId = winningTeamId;
    }

    public String getWinningTeamName() {
        return winningTeamName;
    }

    public void setWinningTeamName(String winningTeamName) {
        this.winningTeamName = winningTeamName;
    }

    public String getResultText() {
        return resultText;
    }

    public void setResultText(String resultText) {
        this.resultText = resultText;
    }
    private PlayerAwardResponse manOfTheMatch;

    public PlayerAwardResponse getManOfTheMatch() { return manOfTheMatch; }
    public void setManOfTheMatch(PlayerAwardResponse award) { this.manOfTheMatch = award; }

}
