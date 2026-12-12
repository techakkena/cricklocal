package com.cricklocal.dto;

import java.util.ArrayList;
import java.util.List;

public class SeriesDetailsResponse {

    private SeriesResponse series;
    private List<SeriesMatchResponse> matches;
    private List<SeriesFixtureResponse> fixtures = new ArrayList<>();
    private List<SeriesStandingResponse> standings;
    private List<SeriesBattingLeaderResponse> topBatsmen;
    private List<SeriesBowlingLeaderResponse> topBowlers;
    private List<SeriesFieldingLeaderResponse> topFielders;

    public SeriesResponse getSeries() {
        return series;
    }

    public void setSeries(SeriesResponse series) {
        this.series = series;
    }

    public List<SeriesMatchResponse> getMatches() {
        return matches;
    }

    public void setMatches(List<SeriesMatchResponse> matches) {
        this.matches = matches;
    }

    public List<SeriesFixtureResponse> getFixtures() {
        return fixtures;
    }

    public void setFixtures(List<SeriesFixtureResponse> fixtures) {
        this.fixtures = fixtures;
    }

    public List<SeriesStandingResponse> getStandings() {
        return standings;
    }

    public void setStandings(List<SeriesStandingResponse> standings) {
        this.standings = standings;
    }

    public List<SeriesBattingLeaderResponse> getTopBatsmen() {
        return topBatsmen;
    }

    public void setTopBatsmen(List<SeriesBattingLeaderResponse> topBatsmen) {
        this.topBatsmen = topBatsmen;
    }

    public List<SeriesBowlingLeaderResponse> getTopBowlers() {
        return topBowlers;
    }

    public void setTopBowlers(List<SeriesBowlingLeaderResponse> topBowlers) {
        this.topBowlers = topBowlers;
    }

    public List<SeriesFieldingLeaderResponse> getTopFielders() {
        return topFielders;
    }

    public void setTopFielders(List<SeriesFieldingLeaderResponse> topFielders) {
        this.topFielders = topFielders;
    }
}
