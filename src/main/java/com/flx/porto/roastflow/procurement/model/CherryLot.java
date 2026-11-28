package com.flx.porto.roastflow.procurement.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "cherry_lots",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cherry_lots_lot_code", columnNames = "lot_code")
        }
)
public class CherryLot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id", nullable = false)
    private Purchase purchase;

    @Column(name = "lot_code", nullable = false, length = 50)
    private String lotCode;

    @Column(
            name = "initial_weight_kg",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal initialWeightKg;

    @Column(
            name = "remaining_weight_kg",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal remainingWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CherryLotStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected CherryLot() {
    }

    public CherryLot(
            Purchase purchase,
            String lotCode,
            BigDecimal initialWeightKg
    ) {
        this.purchase = purchase;
        this.lotCode = lotCode;
        this.initialWeightKg = initialWeightKg;
        this.remainingWeightKg = initialWeightKg;
        this.status = CherryLotStatus.AVAILABLE;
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

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Purchase getPurchase() {
        return purchase;
    }

    public String getLotCode() {
        return lotCode;
    }

    public BigDecimal getInitialWeightKg() {
        return initialWeightKg;
    }

    public BigDecimal getRemainingWeightKg() {
        return remainingWeightKg;
    }

    public CherryLotStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void ensureProcessableOn(LocalDate processingStartDate) {
        if (processingStartDate.isBefore(purchase.getPurchaseDate())) {
            throw new BusinessRuleViolationException(
                    "Processing cannot start before the cherry purchase date");
        }
    }

    public void returnUnprocessedWeight(BigDecimal quantity) {
        BigDecimal restored = remainingWeightKg.add(quantity);

        if (restored.compareTo(initialWeightKg) > 0) {
            throw new IllegalStateException(
                    "Returned weight would exceed the lot's initial weight: " + lotCode);
        }

        this.remainingWeightKg = restored;
        this.status = CherryLotStatus.AVAILABLE;
    }

    public void decreaseRemainingWeight(BigDecimal quantity) {

        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleViolationException(
                    "Quantity must be greater than zero");
        }

        if (quantity.compareTo(remainingWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Quantity exceeds remaining cherry lot weight");
        }

        this.remainingWeightKg =
                this.remainingWeightKg.subtract(quantity);

        if (this.remainingWeightKg.compareTo(BigDecimal.ZERO) == 0) {
            this.status = CherryLotStatus.DEPLETED;
        }
    }
}