package com.flx.porto.roastflow.processing.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateProcessingBatchRequest(

        @NotNull
        UUID cherryLotId,

        // Empty: generated from the PROCESSING_BATCH code format (ADR-030).
        @Size(max = 50, message = "Batch code must not exceed 50 characters")
        String batchCode,

        @NotNull
        ProcessingMethod processingMethod,

        @NotNull
        @DecimalMin(
                value = "0.001",
                message = "Input weight must be greater than zero"
        )
        @Digits(integer = 12, fraction = 3, message = "Input weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal inputWeightKg,

        @NotNull
        LocalDate startDate
) {
}
