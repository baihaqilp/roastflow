package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

// The stock one line actually took; cancellation returns exactly this, and traceability follows it back to the roast.
@Entity
@Table(name = "sale_line_allocations")
public class SaleLineAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_line_id", nullable = false, updatable = false)
    private SaleLine line;

    @Enumerated(EnumType.STRING)
    @Column(name = "lot_type", nullable = false, length = 30, updatable = false)
    private InventoryLotType lotType;

    @Column(name = "lot_id", nullable = false, updatable = false)
    private UUID lotId;

    @Column(name = "lot_code", nullable = false, length = 50, updatable = false)
    private String lotCode;

    @Column(updatable = false)
    private Integer pcs;

    @Column(name = "quantity_kg", nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal quantityKg;

    protected SaleLineAllocation() {
    }

    SaleLineAllocation(SaleLine line, InventoryLotType lotType, UUID lotId, String lotCode, Integer pcs, BigDecimal quantityKg) {
        this.line = line;
        this.lotType = lotType;
        this.lotId = lotId;
        this.lotCode = lotCode;
        this.pcs = pcs;
        this.quantityKg = quantityKg;
    }

    public UUID getId() {
        return id;
    }

    public InventoryLotType getLotType() {
        return lotType;
    }

    public UUID getLotId() {
        return lotId;
    }

    public String getLotCode() {
        return lotCode;
    }

    public Integer getPcs() {
        return pcs;
    }

    public BigDecimal getQuantityKg() {
        return quantityKg;
    }
}
