package com.flx.porto.roastflow.processing.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "processing_batches",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_processing_batches_batch_code",
                        columnNames = "batch_code"
                )
        }
)
public class ProcessingBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cherry_lot_id", nullable = false)
    private CherryLot cherryLot;

    @Column(name = "batch_code", nullable = false, length = 50)
    private String batchCode;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "processing_method",
            nullable = false,
            length = 30
    )
    private ProcessingMethod processingMethod;

    @Column(
            name = "input_weight_kg",
            nullable = false,
            precision = 15,
            scale = 3
    )
    private BigDecimal inputWeightKg;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "drying_start_date")
    private LocalDate dryingStartDate;

    @Column(name = "drying_end_date")
    private LocalDate dryingEndDate;

    @Column(name = "output_green_bean_kg", precision = 15, scale = 3)
    private BigDecimal outputGreenBeanKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProcessingStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "started_by")
    private UUID startedBy;

    @Column(name = "drying_started_by")
    private UUID dryingStartedBy;

    @Column(name = "completed_by")
    private UUID completedBy;

    @Column(name = "canceled_by")
    private UUID canceledBy;

    @Column(name = "canceled_date")
    private LocalDate canceledDate;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @OneToMany(mappedBy = "processingBatch")
    @OrderBy("sequenceNo")
    private List<ProcessingStep> steps = new ArrayList<>();

    protected ProcessingBatch() {
    }

    public ProcessingBatch(
            CherryLot cherryLot,
            String batchCode,
            ProcessingMethod processingMethod,
            BigDecimal inputWeightKg,
            LocalDate startDate
    ) {
        this.cherryLot = cherryLot;
        this.batchCode = batchCode;
        this.processingMethod = processingMethod;
        this.inputWeightKg = inputWeightKg;
        this.startDate = startDate;
        this.status = ProcessingStatus.PLANNED;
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

    public CherryLot getCherryLot() {
        return cherryLot;
    }

    public String getBatchCode() {
        return batchCode;
    }

    public ProcessingMethod getProcessingMethod() {
        return processingMethod;
    }

    public BigDecimal getInputWeightKg() {
        return inputWeightKg;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getDryingStartDate() {
        return dryingStartDate;
    }

    public LocalDate getDryingEndDate() {
        return dryingEndDate;
    }

    public BigDecimal getOutputGreenBeanKg() {
        return outputGreenBeanKg;
    }

    public ProcessingStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void startProcessing() {

        if (status != ProcessingStatus.PLANNED) {
            throw new InvalidStateTransitionException(
                    "Processing batch can only start from PLANNED status"
            );
        }

        this.status = ProcessingStatus.PROCESSING;
    }

    // Called by the service right after a transition; the status just reached decides which column gets the actor.
    public void recordTransitionActor(UUID actor) {
        switch (status) {
            case PROCESSING -> startedBy = actor;
            case DRYING -> dryingStartedBy = actor;
            case COMPLETED -> completedBy = actor;
            case CANCELED -> canceledBy = actor;
            case PLANNED -> throw new IllegalStateException("A planned batch has no transition to attribute");
        }
    }

    public UUID getStartedBy() {
        return startedBy;
    }

    public UUID getDryingStartedBy() {
        return dryingStartedBy;
    }

    public UUID getCompletedBy() {
        return completedBy;
    }

    public UUID getCanceledBy() {
        return canceledBy;
    }

    public LocalDate getCanceledDate() {
        return canceledDate;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    // Returns true when no cherry has been touched yet, so the caller must put the input weight back on the lot.
    public boolean cancel(LocalDate canceledDate, String reason) {

        if (status != ProcessingStatus.PLANNED && status != ProcessingStatus.PROCESSING) {
            throw new InvalidStateTransitionException(
                    "Only PLANNED or PROCESSING batches can be canceled"
            );
        }

        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("Cancellation reason is required");
        }

        // Once processing started the cherry is depulped or fermented and cannot return to stock.
        boolean returnsCherry = status == ProcessingStatus.PLANNED;

        if (!returnsCherry && canceledDate.isBefore(lastKnownDate())) {
            throw new BusinessRuleViolationException(
                    "Cancellation date cannot be before " + lastKnownDate()
            );
        }

        this.canceledDate = canceledDate;
        this.cancellationReason = reason;
        this.status = ProcessingStatus.CANCELED;
        return returnsCherry;
    }

    public List<ProcessingStep> getSteps() {
        return Collections.unmodifiableList(steps);
    }

    // Steps follow the method's fixed order; dates may not go backwards between steps.
    public ProcessingStep recordStep(
            ProcessingStepType stepType,
            LocalDate stepStartDate,
            LocalDate stepEndDate,
            BigDecimal weightKg,
            String notes
    ) {

        if (status != ProcessingStatus.PROCESSING) {
            throw new InvalidStateTransitionException(
                    "Processing steps can only be recorded while the batch is PROCESSING"
            );
        }

        List<ProcessingStepType> plan = processingMethod.stepsBeforeDrying();
        if (steps.size() >= plan.size()) {
            throw new BusinessRuleViolationException(
                    "All " + processingMethod + " steps are already recorded; start drying next"
            );
        }

        ProcessingStepType expected = plan.get(steps.size());
        if (stepType != expected) {
            throw new BusinessRuleViolationException(
                    "Next " + processingMethod + " step must be " + expected + ", not " + stepType
            );
        }

        if (stepStartDate.isBefore(lastKnownDate())) {
            throw new BusinessRuleViolationException(
                    "Step start date cannot be before " + lastKnownDate()
            );
        }

        if (stepEndDate != null && stepEndDate.isBefore(stepStartDate)) {
            throw new BusinessRuleViolationException(
                    "Step end date cannot be before step start date"
            );
        }

        if (weightKg != null && weightKg.signum() <= 0) {
            throw new BusinessRuleViolationException(
                    "Step weight must be greater than zero"
            );
        }

        ProcessingStep step = new ProcessingStep(
                this, stepType, steps.size() + 1, stepStartDate, stepEndDate, weightKg, notes);
        steps.add(step);
        return step;
    }

    private LocalDate lastKnownDate() {
        return steps.isEmpty() ? startDate : steps.getLast().lastKnownDate();
    }

    public void startDrying(LocalDate dryingStartDate) {

        if (status != ProcessingStatus.PROCESSING) {
            throw new InvalidStateTransitionException(
                    "Drying can only start when processing batch is PROCESSING"
            );
        }

        if (dryingStartDate == null) {
            throw new BusinessRuleViolationException(
                    "Drying start date is required"
            );
        }

        if (dryingStartDate.isBefore(startDate)) {
            throw new BusinessRuleViolationException(
                    "Drying start date cannot be before processing start date"
            );
        }

        List<ProcessingStepType> plan = processingMethod.stepsBeforeDrying();
        if (steps.size() < plan.size()) {
            throw new BusinessRuleViolationException(
                    plan.get(steps.size()) + " must be recorded before drying"
            );
        }

        if (dryingStartDate.isBefore(lastKnownDate())) {
            throw new BusinessRuleViolationException(
                    "Drying start date cannot be before the last processing step (" + lastKnownDate() + ")"
            );
        }

        this.dryingStartDate = dryingStartDate;
        this.status = ProcessingStatus.DRYING;
    }

    public void complete(
            LocalDate dryingEndDate,
            BigDecimal outputGreenBeanKg
    ) {

        if (status != ProcessingStatus.DRYING) {
            throw new InvalidStateTransitionException(
                    "Processing batch can only be completed from DRYING status"
            );
        }

        if (dryingStartDate == null) {
            throw new IllegalStateException(
                    "Drying start date is required"
            );
        }

        if (dryingEndDate.isBefore(dryingStartDate)) {
            throw new BusinessRuleViolationException(
                    "Drying end date cannot be before drying start date"
            );
        }

        if (outputGreenBeanKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleViolationException(
                    "Output green bean weight must be greater than zero"
            );
        }

        if (outputGreenBeanKg.compareTo(inputWeightKg) > 0) {
            throw new BusinessRuleViolationException(
                    "Output green bean weight cannot exceed input weight"
            );
        }

        this.dryingEndDate = dryingEndDate;
        this.outputGreenBeanKg = outputGreenBeanKg;
        this.status = ProcessingStatus.COMPLETED;
    }
}