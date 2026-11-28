package com.flx.porto.roastflow.roasting.model;

import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Created only through RoastedCoffeeLot.recordWeighing; keeps what the books said next to what the scale showed.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "roasted_coffee_weighings")
public class RoastedCoffeeWeighing {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roasted_coffee_lot_id", nullable = false)
    private RoastedCoffeeLot lot;

    @Column(name = "weighed_date", nullable = false)
    private LocalDate weighedDate;

    @Column(name = "recorded_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal recordedWeightKg;

    @Column(name = "measured_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal measuredWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdjustmentReason reason;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected RoastedCoffeeWeighing() {
    }

    RoastedCoffeeWeighing(RoastedCoffeeLot lot, LocalDate weighedDate, BigDecimal recordedWeightKg, BigDecimal measuredWeightKg,
          AdjustmentReason reason, String notes) {
        this.lot = lot;
        this.weighedDate = weighedDate;
        this.recordedWeightKg = recordedWeightKg;
        this.measuredWeightKg = measuredWeightKg;
        this.reason = reason;
        this.notes = notes;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public RoastedCoffeeLot getLot() {
        return lot;
    }

    public BigDecimal getRecordedWeightKg() {
        return recordedWeightKg;
    }

    public BigDecimal getMeasuredWeightKg() {
        return measuredWeightKg;
    }

    public BigDecimal getDifferenceKg() {
        return measuredWeightKg.subtract(recordedWeightKg);
    }

    public WeighingResponse toResponse() {
        return new WeighingResponse(id, lot.getId(), weighedDate, recordedWeightKg, measuredWeightKg,
                getDifferenceKg(), reason, notes);
    }
}
