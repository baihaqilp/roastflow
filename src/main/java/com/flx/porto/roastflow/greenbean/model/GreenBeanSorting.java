package com.flx.porto.roastflow.greenbean.model;

import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Created only through GreenBeanLot.sort, which has already validated the weights.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "green_bean_sortings")
public class GreenBeanSorting {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_lot_id", nullable = false)
    private GreenBeanLot sourceLot;

    @Column(name = "sorted_date", nullable = false)
    private LocalDate sortedDate;

    @Column(name = "input_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal inputWeightKg;

    @Column(name = "good_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal goodWeightKg;

    @Column(name = "defect_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal defectWeightKg;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected GreenBeanSorting() {
    }

    GreenBeanSorting(
            GreenBeanLot sourceLot,
            LocalDate sortedDate,
            BigDecimal inputWeightKg,
            BigDecimal goodWeightKg,
            BigDecimal defectWeightKg,
            String notes
    ) {
        this.sourceLot = sourceLot;
        this.sortedDate = sortedDate;
        this.inputWeightKg = inputWeightKg;
        this.goodWeightKg = goodWeightKg;
        this.defectWeightKg = defectWeightKg;
        this.notes = notes;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
    }

    public BigDecimal getUnaccountedWeightKg() {
        return inputWeightKg.subtract(goodWeightKg).subtract(defectWeightKg);
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public GreenBeanLot getSourceLot() {
        return sourceLot;
    }

    public LocalDate getSortedDate() {
        return sortedDate;
    }

    public BigDecimal getInputWeightKg() {
        return inputWeightKg;
    }

    public BigDecimal getGoodWeightKg() {
        return goodWeightKg;
    }

    public BigDecimal getDefectWeightKg() {
        return defectWeightKg;
    }

    public String getNotes() {
        return notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
