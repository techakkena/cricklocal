package com.cricklocal.entity;

import com.cricklocal.enums.FixtureSourceOutcome;
import jakarta.persistence.*;

@Entity
@Table(
    name = "series_fixture_draw_pool_options",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_fixture_pool_source_outcome",
            columnNames = {
                "slot_id",
                "source_fixture_id",
                "source_outcome"
            }
        )
    }
)
public class SeriesFixtureDrawPoolOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private SeriesFixtureSlot slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_fixture_id", nullable = false)
    private SeriesFixture sourceFixture;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_outcome", nullable = false, length = 10)
    private FixtureSourceOutcome sourceOutcome;

    public Long getId() {
        return id;
    }

    public SeriesFixtureSlot getSlot() {
        return slot;
    }

    public void setSlot(SeriesFixtureSlot slot) {
        this.slot = slot;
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
}