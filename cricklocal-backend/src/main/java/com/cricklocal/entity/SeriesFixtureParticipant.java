package com.cricklocal.entity;

import com.cricklocal.enums.FixtureParticipantType;
import com.cricklocal.enums.MatchTeamSide;
import jakarta.persistence.*;

@Entity
@Table(
    name = "series_fixture_participants",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_series_fixture_participant_side",
            columnNames = {"match_id", "side"}
        )
    }
)
public class SeriesFixtureParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MatchTeamSide side;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FixtureParticipantType participantType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_match_id")
    private Match sourceMatch;

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public MatchTeamSide getSide() {
        return side;
    }

    public void setSide(MatchTeamSide side) {
        this.side = side;
    }

    public FixtureParticipantType getParticipantType() {
        return participantType;
    }

    public void setParticipantType(FixtureParticipantType participantType) {
        this.participantType = participantType;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public Match getSourceMatch() {
        return sourceMatch;
    }

    public void setSourceMatch(Match sourceMatch) {
        this.sourceMatch = sourceMatch;
    }
}