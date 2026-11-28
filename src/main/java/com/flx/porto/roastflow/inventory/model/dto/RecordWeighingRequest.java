package com.flx.porto.roastflow.inventory.model.dto;

import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordWeighingRequest(

        @NotNull(message = "Weighed date is required")
        @PastOrPresent(message = "Weighed date cannot be in the future")
        LocalDate weighedDate,

        @NotNull(message = "Measured weight is required")
        @DecimalMin(value = "0", message = "Measured weight cannot be negative")
        @Digits(integer = 12, fraction = 3, message = "Measured weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal measuredWeightKg,

        @NotNull(message = "Reason is required")
        AdjustmentReason reason,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
