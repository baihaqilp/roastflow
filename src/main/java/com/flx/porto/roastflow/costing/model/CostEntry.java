package com.flx.porto.roastflow.costing.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.costing.common.CostCategory;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

// An extra cost of one batch (labour, gas, water); the batch is referenced by id because it belongs to another module.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "cost_entries")
public class CostEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30, updatable = false)
    private CostTargetType targetType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private UUID targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private CostCategory category;

    @Column(nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(length = 500, updatable = false)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected CostEntry() {
    }

    public CostEntry(CostTargetType targetType, UUID targetId, CostCategory category, BigDecimal amount, String notes) {
        if (amount.signum() <= 0) {
            throw new BusinessRuleViolationException("A cost must be greater than zero");
        }
        this.targetType = targetType;
        this.targetId = targetId;
        this.category = category;
        this.amount = amount;
        this.notes = notes == null || notes.isBlank() ? null : notes.trim();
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

    public CostTargetType getTargetType() {
        return targetType;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public CostCategory getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getNotes() {
        return notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
