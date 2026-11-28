package com.flx.porto.roastflow.procurement.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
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
@Table(name = "purchases")
public class Purchase {

    // NUMERIC(18,2): money keeps 2 decimals and at most 16 integer digits.
    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal MAX_TOTAL_AMOUNT = new BigDecimal("9999999999999999.99");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "farm_id", nullable = false)
    private Farm farm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variety_id", nullable = false)
    private CoffeeVariety variety;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "price_per_kg", nullable = false, precision = 15, scale = 2)
    private BigDecimal pricePerKg;

    @Column(name = "total_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal totalWeightKg;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PurchaseCommodity commodity;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Purchase() {
    }

    public Purchase(
            Supplier supplier,
            Farm farm,
            CoffeeVariety variety,
            LocalDate purchaseDate,
            BigDecimal pricePerKg,
            BigDecimal totalWeightKg
    ) {
        this(supplier, farm, variety, purchaseDate, pricePerKg, totalWeightKg, PurchaseCommodity.CHERRY);
    }

    public Purchase(
            Supplier supplier,
            Farm farm,
            CoffeeVariety variety,
            LocalDate purchaseDate,
            BigDecimal pricePerKg,
            BigDecimal totalWeightKg,
            PurchaseCommodity commodity
    ) {
        this.commodity = commodity;
        this.supplier = supplier;
        this.farm = farm;
        this.variety = variety;
        this.purchaseDate = purchaseDate;
        this.pricePerKg = pricePerKg;
        this.totalWeightKg = totalWeightKg;
        this.totalAmount = calculateTotalAmount(pricePerKg, totalWeightKg);
    }

    // Rounded here, not by PostgreSQL, so the created response equals the stored value (ADR-013).
    private static BigDecimal calculateTotalAmount(BigDecimal pricePerKg, BigDecimal totalWeightKg) {
        BigDecimal amount = pricePerKg.multiply(totalWeightKg).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        if (amount.signum() <= 0) {
            throw new BusinessRuleViolationException("Total amount must be greater than zero after rounding");
        }
        if (amount.compareTo(MAX_TOTAL_AMOUNT) > 0) {
            throw new BusinessRuleViolationException("Total amount exceeds the maximum supported value");
        }
        return amount;
    }

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public void ensureCommodity(PurchaseCommodity expected) {
        if (commodity != expected) {
            throw new BusinessRuleViolationException(
                    "Purchase is a " + commodity + " purchase, expected " + expected);
        }
    }

    // Lots split the purchased weight; together they may never exceed what was bought.
    public void ensureCanAllocate(BigDecimal alreadyAllocatedKg, BigDecimal requestedKg) {
        BigDecimal unallocatedKg = totalWeightKg.subtract(alreadyAllocatedKg);

        if (requestedKg.compareTo(unallocatedKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Lot weight " + requestedKg.stripTrailingZeros().toPlainString()
                            + " kg exceeds unallocated purchase weight "
                            + unallocatedKg.stripTrailingZeros().toPlainString() + " kg"
            );
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public Farm getFarm() {
        return farm;
    }

    public CoffeeVariety getVariety() {
        return variety;
    }

    public LocalDate getPurchaseDate() {
        return purchaseDate;
    }

    public BigDecimal getPricePerKg() {
        return pricePerKg;
    }

    public BigDecimal getTotalWeightKg() {
        return totalWeightKg;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public PurchaseCommodity getCommodity() {
        return commodity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}