package com.cricklocal.entity;

import com.cricklocal.enums.FixtureParticipantType;
import com.cricklocal.enums.FixtureSourceOutcome;
import com.cricklocal.enums.MatchTeamSide;
import jakarta.persistence.*;

@Entity
@Table(
    name = "series_fixture_slots",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_series_fixture_slot_side",
            columnNames = {"fixture_id", "side"}
        )
    }
)
public class SeriesFixtureSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fixture_id", nullable = false)
    private SeriesFixture fixture;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MatchTeamSide side;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_type", nullable = false, length = 30)
    private FixtureParticipantType participantType;

    // Directly assigned team or a team resolved from progression/draw.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    // Source fixture for MATCH_WINNER or MATCH_LOSER.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_fixture_id")
    private SeriesFixture sourceFixture;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_outcome", length = 10)
    private FixtureSourceOutcome sourceOutcome;

    @Column(name = "draw_confirmed", nullable = false)
    private boolean drawConfirmed = false;

    public Long getId() {
        return id;
    }

    public SeriesFixture getFixture() {
        return fixture;
    }

    public void setFixture(SeriesFixture fixture) {
        this.fixture = fixture;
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

    public SeriesFixture getSourceFixture() {
        return sourceFixture;
    }

    public void setSourceFixture(SeriesFixture sourceFixture) {
        this.sourceFixture = sourceFixture;
    }

    public FixtureSourceOutcome getSourceOutcome() {
        return sourceOutcome;
    }

    public void setSourceOutcome(FixtureSourceOutcome sourceOutcome) {
        this.sourceOutcome = sourceOutcome;
    }

    public boolean isDrawConfirmed() {
        return drawConfirmed;
    }

    public void setDrawConfirmed(boolean drawConfirmed) {
        this.drawConfirmed = drawConfirmed;
    }
}
