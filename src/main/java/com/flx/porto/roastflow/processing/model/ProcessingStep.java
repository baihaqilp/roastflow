package com.flx.porto.roastflow.processing.model;

import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// Recorded once and never edited; created only through ProcessingBatch.recordStep.
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "processing_steps")
public class ProcessingStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "processing_batch_id", nullable = false)
    private ProcessingBatch processingBatch;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false, length = 30)
    private ProcessingStepType stepType;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "weight_kg", precision = 15, scale = 3)
    private BigDecimal weightKg;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected ProcessingStep() {
    }

    ProcessingStep(
            ProcessingBatch processingBatch,
            ProcessingStepType stepType,
            int sequenceNo,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal weightKg,
            String notes
    ) {
        this.processingBatch = processingBatch;
        this.stepType = stepType;
        this.sequenceNo = sequenceNo;
        this.startDate = startDate;
        this.endDate = endDate;
        this.weightKg = weightKg;
        this.notes = notes;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = OffsetDateTime.now();
    }

    // The latest date this step is known to have happened on; the next step cannot be earlier.
    LocalDate lastKnownDate() {
        return endDate != null ? endDate : startDate;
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

    public ProcessingStepType getStepType() {
        return stepType;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public String getNotes() {
        return notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
