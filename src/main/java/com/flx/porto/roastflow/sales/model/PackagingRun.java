package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.common.PackagingRunStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Pieces of one product packed from one roasted lot. The roasted lot is referenced by id: its stock belongs to roasting.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "packaging_runs")
public class PackagingRun {

    private static final BigDecimal GRAMS_PER_KG = new BigDecimal(1000);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(nullable = false, length = 50, updatable = false)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(name = "roasted_coffee_lot_id", nullable = false, updatable = false)
    private UUID roastedCoffeeLotId;

    @Column(name = "packed_date", nullable = false, updatable = false)
    private LocalDate packedDate;

    @Column(nullable = false, updatable = false)
    private int pcs;

    @Column(name = "remaining_pcs", nullable = false)
    private int remainingPcs;

    @Column(name = "packed_weight_kg", nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal packedWeightKg;

    @Column(name = "roasted_used_kg", nullable = false, precision = 15, scale = 3, updatable = false)
    private BigDecimal roastedUsedKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PackagingRunStatus status = PackagingRunStatus.AVAILABLE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected PackagingRun() {
    }

    public PackagingRun(String code, Product product, UUID roastedCoffeeLotId, LocalDate packedDate, int pcs, BigDecimal roastedUsedKg) {
        if (pcs <= 0) {
            throw new BusinessRuleViolationException("Pieces must be at least 1");
        }
        BigDecimal packed = packedWeightOf(product, pcs);
        // What leaves the roasted lot covers at least the net weight packed; the rest is grinding and handling loss.
        if (roastedUsedKg.compareTo(packed) < 0) {
            throw new BusinessRuleViolationException("Roasted coffee used (" + plain(roastedUsedKg) + " kg) is less than "
                    + pcs + " x " + product.getNetWeightG() + " g = " + plain(packed) + " kg");
        }
        this.code = code;
        this.product = product;
        this.roastedCoffeeLotId = roastedCoffeeLotId;
        this.packedDate = packedDate;
        this.pcs = pcs;
        this.remainingPcs = pcs;
        this.packedWeightKg = packed;
        this.roastedUsedKg = roastedUsedKg;
    }

    // Pieces leave in FIFO order across runs; the caller chooses how many this run gives.
    public void take(int takenPcs) {
        if (takenPcs <= 0 || takenPcs > remainingPcs) {
            throw new IllegalArgumentException("Cannot take " + takenPcs + " of " + remainingPcs + " pieces from " + code);
        }
        remainingPcs -= takenPcs;
        status = remainingPcs == 0 ? PackagingRunStatus.DEPLETED : PackagingRunStatus.AVAILABLE;
    }

    public void giveBack(int returnedPcs) {
        if (returnedPcs <= 0 || remainingPcs + returnedPcs > pcs) {
            throw new BusinessRuleViolationException("Returning " + returnedPcs + " pieces would exceed the " + pcs + " packed in " + code);
        }
        remainingPcs += returnedPcs;
        status = PackagingRunStatus.AVAILABLE;
    }

    public static BigDecimal packedWeightOf(Product product, int pcs) {
        return BigDecimal.valueOf((long) product.getNetWeightG() * pcs).divide(GRAMS_PER_KG).setScale(3);
    }

    public BigDecimal getPackagingLossKg() {
        return roastedUsedKg.subtract(packedWeightKg);
    }

    public BigDecimal getRemainingWeightKg() {
        return packedWeightOf(product, remainingPcs);
    }

    private static String plain(BigDecimal kg) {
        return kg.stripTrailingZeros().toPlainString();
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

    public String getCode() {
        return code;
    }

    public Product getProduct() {
        return product;
    }

    public UUID getRoastedCoffeeLotId() {
        return roastedCoffeeLotId;
    }

    public LocalDate getPackedDate() {
        return packedDate;
    }

    public int getPcs() {
        return pcs;
    }

    public int getRemainingPcs() {
        return remainingPcs;
    }

    public BigDecimal getPackedWeightKg() {
        return packedWeightKg;
    }

    public BigDecimal getRoastedUsedKg() {
        return roastedUsedKg;
    }

    public PackagingRunStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
