package com.flx.porto.roastflow.processing.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CompleteProcessingBatchRequest(

        @NotNull
        @DecimalMin(
                value = "0.001",
                message = "Output green bean weight must be greater than zero"
        )
        @Digits(integer = 12, fraction = 3, message = "Output green bean weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal outputGreenBeanKg,

        @NotNull
        @PastOrPresent(message = "Drying end date cannot be in the future")
        LocalDate dryingEndDate,

        @NotNull
        @PastOrPresent(message = "Hulling date cannot be in the future")
        LocalDate hullingDate,

        // Empty: generated from the GREEN_BEAN_LOT code format (ADR-030).
        @Size(max = 50, message = "Green bean lot code must not exceed 50 characters")
        String greenBeanLotCode
) {
}
