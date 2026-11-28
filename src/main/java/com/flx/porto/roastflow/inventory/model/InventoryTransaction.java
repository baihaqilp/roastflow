package com.flx.porto.roastflow.inventory.model;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "inventory_transactions")
public class InventoryTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "lot_id", nullable = false)
    private UUID lotId;

    @Enumerated(EnumType.STRING)
    @Column(name = "lot_type", nullable = false, length = 30)
    private InventoryLotType lotType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    private InventoryTransactionType transactionType;

    @Column(name = "quantity_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityKg;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected InventoryTransaction() {
    }

    public InventoryTransaction(
            UUID lotId,
            InventoryLotType lotType,
            InventoryTransactionType transactionType,
            BigDecimal quantityKg,
            String referenceType,
            UUID referenceId) {

        this.lotId = lotId;
        this.lotType = lotType;
        this.transactionType = transactionType;
        this.quantityKg = quantityKg;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public UUID getLotId() {
        return lotId;
    }

    public InventoryLotType getLotType() {
        return lotType;
    }

    public InventoryTransactionType getTransactionType() {
        return transactionType;
    }

    public BigDecimal getQuantityKg() {
        return quantityKg;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}