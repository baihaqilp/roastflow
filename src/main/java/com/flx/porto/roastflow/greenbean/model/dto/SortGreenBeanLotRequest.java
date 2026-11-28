package com.flx.porto.roastflow.greenbean.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

// A lot code is required for each output that has weight; a zero output creates no lot.
public record SortGreenBeanLotRequest(

        @NotNull(message = "Sorted date is required")
        @PastOrPresent(message = "Sorted date cannot be in the future")
        LocalDate sortedDate,

        @NotNull(message = "Input weight is required")
        @DecimalMin(value = "0.001", message = "Input weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Input weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal inputWeightKg,

        @NotNull(message = "GOOD weight is required")
        @DecimalMin(value = "0", message = "GOOD weight cannot be negative")
        @Digits(integer = 12, fraction = 3, message = "GOOD weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal goodWeightKg,

        @NotNull(message = "DEFECT weight is required")
        @DecimalMin(value = "0", message = "DEFECT weight cannot be negative")
        @Digits(integer = 12, fraction = 3, message = "DEFECT weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal defectWeightKg,

        @Size(max = 50, message = "GOOD lot code must not exceed 50 characters")
        String goodLotCode,

        @Size(max = 50, message = "DEFECT lot code must not exceed 50 characters")
        String defectLotCode,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
