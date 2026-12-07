package com.cricklocal.dto;

import java.util.List;

public class SeriesDetailsResponse {

    private SeriesResponse series;
    private List<SeriesMatchResponse> matches;
    private List<SeriesStandingResponse> standings;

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

    public List<SeriesStandingResponse> getStandings() {
        return standings;
    }

    public void setStandings(List<SeriesStandingResponse> standings) {
        this.standings = standings;
    }
}
