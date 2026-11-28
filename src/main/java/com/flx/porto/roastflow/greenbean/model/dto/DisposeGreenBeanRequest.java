package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.common.DispositionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DisposeGreenBeanRequest(

        @NotNull(message = "Disposition type is required")
        DispositionType dispositionType,

        @NotNull(message = "Disposition date is required")
        @PastOrPresent(message = "Disposition date cannot be in the future")
        LocalDate dispositionDate,

        @NotNull(message = "Weight is required")
        @DecimalMin(value = "0.001", message = "Weight must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal weightKg,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
