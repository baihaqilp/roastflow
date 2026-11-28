package com.flx.porto.roastflow.processing.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.ProcessingStep;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ProcessingStepResponse(
        UUID id,
        UUID processingBatchId,
        ProcessingStepType stepType,
        int sequenceNo,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal weightKg,
        String notes,
        OffsetDateTime createdAt
) {

    public static ProcessingStepResponse from(ProcessingStep step) {
        return new ProcessingStepResponse(
                step.getId(),
                step.getProcessingBatch().getId(),
                step.getStepType(),
                step.getSequenceNo(),
                step.getStartDate(),
                step.getEndDate(),
                step.getWeightKg(),
                step.getNotes(),
                step.getCreatedAt()
        );
    }
}
