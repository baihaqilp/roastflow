package com.flx.porto.roastflow.roasting.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "roasting_batches")
public class RoastingBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "batch_code", nullable = false, length = 50)
    private String batchCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "green_bean_lot_id", nullable = false)
    private GreenBeanLot greenBeanLot;

    @Column(name = "roast_date", nullable = false)
    private LocalDate roastDate;

    @Column(name = "input_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal inputWeightKg;

    @Column(name = "output_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal outputWeightKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "roast_level", nullable = false, length = 20)
    private RoastLevel roastLevel;

    @Column(name = "profile_notes", length = 500)
    private String profileNotes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected RoastingBatch() {
    }

    // Stores the measured weights; the ±20% loss in docs/DOMAIN.md §6 is only an estimate and is never assumed.
    public RoastingBatch(
            String batchCode,
            GreenBeanLot greenBeanLot,
            LocalDate roastDate,
            BigDecimal inputWeightKg,
            BigDecimal outputWeightKg,
            RoastLevel roastLevel,
            String profileNotes
    ) {
        if (outputWeightKg.signum() <= 0) {
            throw new BusinessRuleViolationException("Roasted output weight must be greater than zero");
        }

        if (outputWeightKg.compareTo(inputWeightKg) >= 0) {
            throw new BusinessRuleViolationException(
                    "Roasted output weight must be lower than the green bean input weight");
        }

        this.batchCode = batchCode;
        this.greenBeanLot = greenBeanLot;
        this.roastDate = roastDate;
        this.inputWeightKg = inputWeightKg;
        this.outputWeightKg = outputWeightKg;
        this.roastLevel = roastLevel;
        this.profileNotes = profileNotes;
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

    public BigDecimal getRoastLossKg() {
        return inputWeightKg.subtract(outputWeightKg);
    }

    // Reporting value only, rounded HALF_UP to 2 decimals like money (ADR-013).
    public BigDecimal getRoastLossPercent() {
        return getRoastLossKg()
                .multiply(BigDecimal.valueOf(100))
                .divide(inputWeightKg, 2, RoundingMode.HALF_UP);
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public String getBatchCode() {
        return batchCode;
    }

    public GreenBeanLot getGreenBeanLot() {
        return greenBeanLot;
    }

    public LocalDate getRoastDate() {
        return roastDate;
    }

    public BigDecimal getInputWeightKg() {
        return inputWeightKg;
    }

    public BigDecimal getOutputWeightKg() {
        return outputWeightKg;
    }

    public RoastLevel getRoastLevel() {
        return roastLevel;
    }

    public String getProfileNotes() {
        return profileNotes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
