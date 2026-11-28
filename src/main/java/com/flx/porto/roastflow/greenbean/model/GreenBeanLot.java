package com.flx.porto.roastflow.greenbean.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.Purchase;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "green_bean_lots",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_green_bean_lots_lot_code",
                        columnNames = "lot_code"
                ),
                @UniqueConstraint(
                        name = "uk_green_bean_lots_processing_batch_id",
                        columnNames = "processing_batch_id"
                )
        }
)
public class GreenBeanLot {

    public static final int MIN_RESTING_DAYS = 14;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Exactly one of processingBatch or purchase is set (chk_green_bean_lots_single_source).
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processing_batch_id")
    private ProcessingBatch processingBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_id")
    private Purchase purchase;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_method", nullable = false, length = 30)
    private ProcessingMethod processingMethod;

    @Column(name = "lot_code", nullable = false, length = 50)
    private String lotCode;

    @Column(
            name = "initial_weight_kg",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal initialWeightKg;

    @Column(
            name = "remaining_weight_kg",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal remainingWeightKg;

    @Column(name = "hulling_date")
    private LocalDate hullingDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private GreenBeanLotStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected GreenBeanLot() {
    }

    public GreenBeanLot(
            ProcessingBatch processingBatch,
            String lotCode,
            LocalDate hullingDate
    ) {

        if (processingBatch.getStatus() != ProcessingStatus.COMPLETED) {
            throw new InvalidStateTransitionException(
                    "Green bean lot can only be created from a COMPLETED processing batch"
            );
        }

        if (hullingDate == null) {
            throw new BusinessRuleViolationException(
                    "Hulling date is required"
            );
        }

        if (hullingDate.isBefore(processingBatch.getDryingEndDate())) {
            throw new BusinessRuleViolationException(
                    "Hulling date cannot be before drying end date"
            );
        }

        this.processingBatch = processingBatch;
        this.processingMethod = processingBatch.getProcessingMethod();
        this.lotCode = lotCode;
        this.initialWeightKg = processingBatch.getOutputGreenBeanKg();
        this.remainingWeightKg = processingBatch.getOutputGreenBeanKg();
        this.hullingDate = hullingDate;
        this.status = GreenBeanLotStatus.AVAILABLE;
    }

    // Bought green bean; the seller's hulling date is optional because it is not always known.
    public GreenBeanLot(
            Purchase purchase,
            String lotCode,
            BigDecimal initialWeightKg,
            ProcessingMethod processingMethod,
            LocalDate sellerHullingDate
    ) {
        purchase.ensureCommodity(PurchaseCommodity.GREEN_BEAN);

        if (sellerHullingDate != null && sellerHullingDate.isAfter(purchase.getPurchaseDate())) {
            throw new BusinessRuleViolationException(
                    "Hulling date cannot be after the purchase date"
            );
        }

        this.purchase = purchase;
        this.lotCode = lotCode;
        this.initialWeightKg = initialWeightKg;
        this.remainingWeightKg = initialWeightKg;
        this.processingMethod = processingMethod;
        this.hullingDate = sellerHullingDate;
        this.status = GreenBeanLotStatus.AVAILABLE;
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

    public UUID getId() {
        return id;
    }

    public ProcessingBatch getProcessingBatch() {
        return processingBatch;
    }

    public Purchase getPurchase() {
        return purchase;
    }

    public ProcessingMethod getProcessingMethod() {
        return processingMethod;
    }

    public String getLotCode() {
        return lotCode;
    }

    public BigDecimal getInitialWeightKg() {
        return initialWeightKg;
    }

    public BigDecimal getRemainingWeightKg() {
        return remainingWeightKg;
    }

    public LocalDate getHullingDate() {
        return hullingDate;
    }

    public GreenBeanLotStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    // Without a known hulling date, resting is counted from the day the bean was bought.
    public LocalDate getRestingStartDate() {
        return hullingDate != null ? hullingDate : purchase.getPurchaseDate();
    }

    public LocalDate getRestingEndDate() {
        return getRestingStartDate().plusDays(MIN_RESTING_DAYS);
    }

    /** Derived from the resting start date rather than stored, so it cannot go stale as days pass. */
    public boolean isReadyForRoasting(LocalDate today) {
        return !today.isBefore(getRestingEndDate());
    }

    public void decreaseRemainingWeight(BigDecimal quantity) {

        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleViolationException(
                    "Quantity must be greater than zero");
        }

        if (quantity.compareTo(remainingWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Quantity exceeds remaining green bean lot weight");
        }

        this.remainingWeightKg = this.remainingWeightKg.subtract(quantity);

        if (this.remainingWeightKg.compareTo(BigDecimal.ZERO) == 0) {
            this.status = GreenBeanLotStatus.DEPLETED;
        }
    }
}
