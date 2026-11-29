package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.common.Grind;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

// A packaged item sold by the piece; its net weight never changes, so stock in pieces converts exactly to kg.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "net_weight_g", nullable = false, updatable = false)
    private int netWeightG;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private Grind grind;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Product() {
    }

    public Product(String name, int netWeightG, Grind grind, BigDecimal price) {
        if (netWeightG <= 0) {
            throw new BusinessRuleViolationException("Net weight must be greater than zero");
        }
        this.name = name.trim();
        this.netWeightG = netWeightG;
        this.grind = grind;
        this.price = requirePositive(price);
    }

    public void update(BigDecimal newPrice, boolean newActive) {
        this.price = requirePositive(newPrice);
        this.active = newActive;
    }

    private static BigDecimal requirePositive(BigDecimal price) {
        if (price.signum() <= 0) {
            throw new BusinessRuleViolationException("Price must be greater than zero");
        }
        return price;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
        updatedAt = createdAt;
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

    public String getName() {
        return name;
    }

    public int getNetWeightG() {
        return netWeightG;
    }

    public Grind getGrind() {
        return grind;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
