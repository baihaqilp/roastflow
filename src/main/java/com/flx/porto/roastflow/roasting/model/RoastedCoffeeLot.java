package com.flx.porto.roastflow.roasting.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Roasted stock from exactly one roasting batch; sales and allocation to orders come later.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "roasted_coffee_lots")
public class RoastedCoffeeLot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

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

    // Roasted coffee taken out to be packed; the caller records the ledger entry and the packed pieces.
    public void consumeForPackaging(BigDecimal quantityKg, LocalDate packedDate) {
        takeOut(quantityKg, packedDate, "Packed date");
    }

    // Sold loose at the POS; the caller records the ledger entry.
    public void consumeForSale(BigDecimal quantityKg, LocalDate saleDate) {
        takeOut(quantityKg, saleDate, "Sale date");
    }

    // A canceled sale puts the weight back; the lot never holds more than it started with.
    public void returnFromSale(BigDecimal quantityKg) {
        BigDecimal restored = remainingWeightKg.add(quantityKg);
        if (restored.compareTo(initialWeightKg) > 0) {
            throw new BusinessRuleViolationException("Returning " + quantityKg.stripTrailingZeros().toPlainString()
                    + " kg would exceed the initial weight of " + roastingBatch.getBatchCode() + "; re-weigh the lot first");
        }
        remainingWeightKg = restored;
        status = RoastedCoffeeLotStatus.AVAILABLE;
    }

    private void takeOut(BigDecimal quantityKg, LocalDate eventDate, String eventLabel) {
        if (eventDate.isBefore(roastingBatch.getRoastDate())) {
            throw new BusinessRuleViolationException(eventLabel + " cannot be before the roast date " + roastingBatch.getRoastDate());
        }
        if (quantityKg.signum() <= 0) {
            throw new BusinessRuleViolationException("Packed quantity must be greater than zero");
        }
        if (quantityKg.compareTo(remainingWeightKg) > 0) {
            throw new BusinessRuleViolationException("Not enough roasted coffee: " + remainingWeightKg.stripTrailingZeros().toPlainString()
                    + " kg left, " + quantityKg.stripTrailingZeros().toPlainString() + " kg requested");
        }
        remainingWeightKg = remainingWeightKg.subtract(quantityKg);
        status = remainingWeightKg.signum() == 0 ? RoastedCoffeeLotStatus.DEPLETED : RoastedCoffeeLotStatus.AVAILABLE;
    }

    // Re-weighed after cooling, degassing or packing; the caller records the matching ledger adjustment.
    public RoastedCoffeeWeighing recordWeighing(LocalDate weighedDate, BigDecimal measuredWeightKg,
                                                AdjustmentReason reason, String notes) {
        if (weighedDate.isBefore(roastingBatch.getRoastDate())) {
            throw new BusinessRuleViolationException("Weighed date cannot be before the roast date " + roastingBatch.getRoastDate());
        }

        if (measuredWeightKg.compareTo(initialWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Measured weight cannot exceed the lot's initial weight " + initialWeightKg.stripTrailingZeros().toPlainString() + " kg");
        }

        RoastedCoffeeWeighing weighing = new RoastedCoffeeWeighing(this, weighedDate, remainingWeightKg, measuredWeightKg, reason, notes);
        this.remainingWeightKg = measuredWeightKg;
        this.status = measuredWeightKg.signum() == 0 ? RoastedCoffeeLotStatus.DEPLETED : RoastedCoffeeLotStatus.AVAILABLE;
        return weighing;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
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
