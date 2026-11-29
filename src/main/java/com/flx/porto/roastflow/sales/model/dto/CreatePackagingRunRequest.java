package com.flx.porto.roastflow.sales.model.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreatePackagingRunRequest(
        // Empty: generated from the PACKAGING_RUN code format (ADR-030).
        @Size(max = 50, message = "Code must not exceed 50 characters")
        String code,
        @NotNull(message = "Product is required")
        UUID productId,
        @NotNull(message = "Roasted coffee lot is required")
        UUID roastedCoffeeLotId,
        @NotNull(message = "Packed date is required")
        @PastOrPresent(message = "Packed date cannot be in the future")
        LocalDate packedDate,
        @NotNull(message = "Pieces are required")
        @Min(value = 1, message = "Pieces must be at least 1")
        @Max(value = 100000, message = "Pieces must not exceed 100000")
        Integer pcs,
        @NotNull(message = "Roasted coffee used is required")
        @DecimalMin(value = "0.001", message = "Roasted coffee used must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Roasted coffee used must have at most 12 integer digits and 3 decimal places")
        BigDecimal roastedUsedKg
) {
}
