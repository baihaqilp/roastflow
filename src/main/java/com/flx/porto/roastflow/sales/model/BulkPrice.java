package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

// Sale price per kg for one lot. Lots are referenced by id only: their stock belongs to the greenbean and roasting modules.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "bulk_prices")
public class BulkPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "green_bean_lot_id", updatable = false)
    private UUID greenBeanLotId;

    @Column(name = "roasted_coffee_lot_id", updatable = false)
    private UUID roastedCoffeeLotId;

    @Column(name = "price_per_kg", nullable = false, precision = 15, scale = 2)
    private BigDecimal pricePerKg;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by")
    private UUID updatedBy;

    protected BulkPrice() {
    }

    public BulkPrice(BulkLotType lotType, UUID lotId, BigDecimal pricePerKg) {
        if (lotType == BulkLotType.GREEN_BEAN) {
            this.greenBeanLotId = lotId;
        } else {
            this.roastedCoffeeLotId = lotId;
        }
        changePrice(pricePerKg);
    }

    public void changePrice(BigDecimal newPricePerKg) {
        if (newPricePerKg.signum() <= 0) {
            throw new BusinessRuleViolationException("Price per kg must be greater than zero");
        }
        this.pricePerKg = newPricePerKg;
    }

    @PrePersist
    @PreUpdate
    protected void touch() {
        updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public BulkLotType getLotType() {
        return greenBeanLotId != null ? BulkLotType.GREEN_BEAN : BulkLotType.ROASTED_COFFEE;
    }

    public UUID getLotId() {
        return greenBeanLotId != null ? greenBeanLotId : roastedCoffeeLotId;
    }

    public BigDecimal getPricePerKg() {
        return pricePerKg;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }
}
