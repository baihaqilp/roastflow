package com.flx.porto.roastflow.roasting.model.dto;

import com.flx.porto.roastflow.roasting.common.RoastLevel;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateRoastingBatchRequest(

        @NotBlank(message = "Batch code is required")
        @Size(max = 50, message = "Batch code must not exceed 50 characters")
        String batchCode,

        @NotNull(message = "Green bean lot ID is required")
        UUID greenBeanLotId,

        @NotNull(message = "Roast date is required")
        @PastOrPresent(message = "Roast date cannot be in the future")
        LocalDate roastDate,

        @NotNull(message = "Input weight is required")
        @DecimalMin(value = "0.001", message = "Input weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Input weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal inputWeightKg,

        @NotNull(message = "Output weight is required")
        @DecimalMin(value = "0.001", message = "Output weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Output weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal outputWeightKg,

        @NotNull(message = "Roast level is required")
        RoastLevel roastLevel,

        @Size(max = 500, message = "Profile notes must not exceed 500 characters")
        String profileNotes
) {
}
