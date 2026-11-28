package com.flx.porto.roastflow.roasting.model;

import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

// Roasted stock from exactly one roasting batch; sales and allocation to orders come later.
@Entity
@Table(name = "roasted_coffee_lots")
public class RoastedCoffeeLot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roasting_batch_id", nullable = false, unique = true)
    private RoastingBatch roastingBatch;

    @Column(name = "initial_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal initialWeightKg;

    @Column(name = "remaining_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal remainingWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoastedCoffeeLotStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected RoastedCoffeeLot() {
    }

    public RoastedCoffeeLot(RoastingBatch roastingBatch) {
        this.roastingBatch = roastingBatch;
        this.initialWeightKg = roastingBatch.getOutputWeightKg();
        this.remainingWeightKg = roastingBatch.getOutputWeightKg();
        this.status = RoastedCoffeeLotStatus.AVAILABLE;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public RoastingBatch getRoastingBatch() {
        return roastingBatch;
    }

    public BigDecimal getInitialWeightKg() {
        return initialWeightKg;
    }

    public BigDecimal getRemainingWeightKg() {
        return remainingWeightKg;
    }

    public RoastedCoffeeLotStatus getStatus() {
        return status;
    }
}
