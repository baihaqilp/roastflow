package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateGreenBeanLotRequest(

        @NotNull(message = "Purchase ID is required")
        UUID purchaseId,

        @NotBlank(message = "Lot code is required")
        @Size(max = 50, message = "Lot code must not exceed 50 characters")
        String lotCode,

        @NotNull(message = "Initial weight is required")
        @DecimalMin(value = "0.001", message = "Initial weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Initial weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal initialWeightKg,

        @NotNull(message = "Processing method is required")
        ProcessingMethod processingMethod,

        @PastOrPresent(message = "Hulling date cannot be in the future")
        LocalDate hullingDate
) {
}
