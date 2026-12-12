package com.flx.porto.roastflow.greenbean.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.Purchase;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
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

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    // Exactly one of processingBatch, purchase or sourceSorting is set (chk_green_bean_lots_single_source).
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "processing_batch_id")
    private ProcessingBatch processingBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_id")
    private Purchase purchase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_sorting_id")
    private GreenBeanSorting sourceSorting;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_method", nullable = false, length = 30)
    private ProcessingMethod processingMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GreenBeanGrade grade = GreenBeanGrade.UNSORTED;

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

    // GOOD or DEFECT part of a sorting; inherits method and resting from the sorted lot.
    public GreenBeanLot(GreenBeanSorting sourceSorting, String lotCode, BigDecimal weightKg, GreenBeanGrade grade) {
        if (grade == GreenBeanGrade.UNSORTED) {
            throw new IllegalArgumentException("A sorted lot must be GOOD or DEFECT");
        }

        GreenBeanLot source = sourceSorting.getSourceLot();
        this.sourceSorting = sourceSorting;
        this.lotCode = lotCode;
        this.initialWeightKg = weightKg;
        this.remainingWeightKg = weightKg;
        this.processingMethod = source.getProcessingMethod();
        this.hullingDate = source.getHullingDate();
        this.grade = grade;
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

    public UUID getCreatedBy() {
        return createdBy;
    }

    public ProcessingBatch getProcessingBatch() {
        return processingBatch;
    }

    public Purchase getPurchase() {
        return purchase;
    }

    public GreenBeanSorting getSourceSorting() {
        return sourceSorting;
    }

    public GreenBeanGrade getGrade() {
        return grade;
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
        if (sourceSorting != null) {
            return sourceSorting.getSourceLot().getRestingStartDate();
        }
        return hullingDate != null ? hullingDate : purchase.getPurchaseDate();
    }

    // Sorting is done on rested bean only and may take part of the lot; the rest stays unsorted.
    public GreenBeanSorting sort(
            LocalDate sortedDate,
            BigDecimal inputWeightKg,
            BigDecimal goodWeightKg,
            BigDecimal defectWeightKg,
            String notes
    ) {
        if (grade != GreenBeanGrade.UNSORTED) {
            throw new BusinessRuleViolationException("Only unsorted lots can be sorted");
        }

        if (!isReadyForRoasting(sortedDate)) {
            throw new BusinessRuleViolationException(
                    "Lot is still resting until " + getRestingEndDate());
        }

        if (goodWeightKg.signum() < 0 || defectWeightKg.signum() < 0) {
            throw new BusinessRuleViolationException("Sorted weights cannot be negative");
        }

        BigDecimal sortedKg = goodWeightKg.add(defectWeightKg);
        if (sortedKg.signum() == 0) {
            throw new BusinessRuleViolationException("Sorting must produce GOOD or DEFECT weight");
        }

        if (sortedKg.compareTo(inputWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "GOOD + DEFECT weight cannot exceed sorted input weight");
        }

        decreaseRemainingWeight(inputWeightKg);
        return new GreenBeanSorting(this, sortedDate, inputWeightKg, goodWeightKg, defectWeightKg, notes);
    }

    // Sorting is mandatory before roasting, so only GOOD lots can be roasted.
    public void consumeForRoasting(BigDecimal quantityKg, LocalDate roastDate) {
        if (grade != GreenBeanGrade.GOOD) {
            throw new BusinessRuleViolationException("Only GOOD lots can be roasted; sort the lot first");
        }

        if (!isReadyForRoasting(roastDate)) {
            throw new BusinessRuleViolationException("Lot is still resting until " + getRestingEndDate());
        }

        if (roastDate.isBefore(sourceSorting.getSortedDate())) {
            throw new BusinessRuleViolationException(
                    "Roast date cannot be before the sorting date " + sourceSorting.getSortedDate());
        }

        decreaseRemainingWeight(quantityKg);
    }

    // The scale reading becomes the remaining weight; the caller records the matching ledger adjustment.
    public GreenBeanWeighing recordWeighing(LocalDate weighedDate, BigDecimal measuredWeightKg,
                                            AdjustmentReason reason, String notes) {
        if (weighedDate.isBefore(inStockSince())) {
            throw new BusinessRuleViolationException("Weighed date cannot be before " + inStockSince());
        }

        // remaining_weight_kg <= initial_weight_kg is a database invariant; a heavier reading means the lot was entered wrong.
        if (measuredWeightKg.compareTo(initialWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Measured weight cannot exceed the lot's initial weight " + initialWeightKg.stripTrailingZeros().toPlainString() + " kg");
        }

        GreenBeanWeighing weighing = new GreenBeanWeighing(this, weighedDate, remainingWeightKg, measuredWeightKg, reason, notes);
        this.remainingWeightKg = measuredWeightKg;
        this.status = measuredWeightKg.signum() == 0 ? GreenBeanLotStatus.DEPLETED : GreenBeanLotStatus.AVAILABLE;
        return weighing;
    }

    private LocalDate inStockSince() {
        if (sourceSorting != null) {
            return sourceSorting.getSortedDate();
        }
        return processingBatch != null ? hullingDate : purchase.getPurchaseDate();
    }

    // Sold loose at the POS: GOOD, or DEFECT as cheap reject; an unsorted lot has not been graded yet (ADR-031).
    public void consumeForSale(BigDecimal quantityKg, LocalDate saleDate) {
        if (grade == GreenBeanGrade.UNSORTED) {
            throw new BusinessRuleViolationException("Only sorted green bean lots can be sold; lot " + lotCode + " is UNSORTED");
        }
        if (saleDate.isBefore(inStockSince())) {
            throw new BusinessRuleViolationException("Sale date cannot be before " + inStockSince());
        }
        decreaseRemainingWeight(quantityKg);
    }

    // A canceled sale puts the weight back; the lot never holds more than it started with.
    public void returnFromSale(BigDecimal quantityKg) {
        BigDecimal restored = remainingWeightKg.add(quantityKg);
        if (restored.compareTo(initialWeightKg) > 0) {
            throw new BusinessRuleViolationException("Returning " + quantityKg.stripTrailingZeros().toPlainString()
                    + " kg would exceed the initial weight of lot " + lotCode + "; re-weigh the lot first");
        }
        remainingWeightKg = restored;
        status = GreenBeanLotStatus.AVAILABLE;
    }

    public GreenBeanDisposition dispose(
            DispositionType dispositionType,
            LocalDate dispositionDate,
            BigDecimal weightKg,
            String notes
    ) {
        if (grade != GreenBeanGrade.DEFECT) {
            throw new BusinessRuleViolationException("Only DEFECT lots can be given away or sold here");
        }

        if (dispositionDate.isBefore(sourceSorting.getSortedDate())) {
            throw new BusinessRuleViolationException(
                    "Disposition date cannot be before the sorting date " + sourceSorting.getSortedDate());
        }

        decreaseRemainingWeight(weightKg);
        return new GreenBeanDisposition(this, dispositionType, dispositionDate, weightKg, notes);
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
