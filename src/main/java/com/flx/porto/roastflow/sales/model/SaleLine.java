package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sale_lines")
public class SaleLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id", nullable = false, updatable = false)
    private Sale sale;

    @Column(name = "line_no", nullable = false, updatable = false)
    private int lineNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "line_type", nullable = false, length = 20, updatable = false)
    private SaleLineType lineType;

    @Column(name = "product_id", updatable = false)
    private UUID productId;

    @Column(name = "green_bean_lot_id", updatable = false)
    private UUID greenBeanLotId;

    @Column(name = "roasted_coffee_lot_id", updatable = false)
    private UUID roastedCoffeeLotId;

    @Column(nullable = false, length = 150, updatable = false)
    private String description;

    @Column(nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal unitPrice;

    @Column(name = "line_amount", nullable = false, precision = 15, scale = 2, updatable = false)
    private BigDecimal lineAmount;

    @OneToMany(mappedBy = "line", cascade = CascadeType.ALL)
    private List<SaleLineAllocation> allocations = new ArrayList<>();

    protected SaleLine() {
    }

    // quantity is pieces for PACKAGED and kg for loose lines; the price is copied so later price changes never alter the receipt.
    SaleLine(Sale sale, int lineNo, SaleLineType lineType, UUID sourceId, String description, BigDecimal quantity, BigDecimal unitPrice) {
        this.sale = sale;
        this.lineNo = lineNo;
        this.lineType = lineType;
        switch (lineType) {
            case PACKAGED -> this.productId = sourceId;
            case ROASTED_BULK -> this.roastedCoffeeLotId = sourceId;
            case GREEN_BEAN_BULK -> this.greenBeanLotId = sourceId;
        }
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        // HALF_UP to whole cents, like purchase totals (ADR-013).
        this.lineAmount = unitPrice.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
    }

    public SaleLineAllocation allocate(InventoryLotType lotType, UUID lotId, String lotCode, Integer pcs, BigDecimal quantityKg) {
        SaleLineAllocation allocation = new SaleLineAllocation(this, lotType, lotId, lotCode, pcs, quantityKg);
        allocations.add(allocation);
        return allocation;
    }

    public UUID getId() {
        return id;
    }

    public Sale getSale() {
        return sale;
    }

    public int getLineNo() {
        return lineNo;
    }

    public SaleLineType getLineType() {
        return lineType;
    }

    public UUID getSourceId() {
        return switch (lineType) {
            case PACKAGED -> productId;
            case ROASTED_BULK -> roastedCoffeeLotId;
            case GREEN_BEAN_BULK -> greenBeanLotId;
        };
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineAmount() {
        return lineAmount;
    }

    public List<SaleLineAllocation> getAllocations() {
        return allocations;
    }
}
