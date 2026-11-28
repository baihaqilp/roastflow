package com.flx.porto.roastflow.processing.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordProcessingStepRequest(

        @NotNull(message = "Step type is required")
        ProcessingStepType stepType,

        @NotNull(message = "Step start date is required")
        @PastOrPresent(message = "Step start date cannot be in the future")
        LocalDate startDate,

        @PastOrPresent(message = "Step end date cannot be in the future")
        LocalDate endDate,

        @DecimalMin(value = "0.001", message = "Step weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Step weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal weightKg,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
