package com.flx.porto.roastflow.sales.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// Name, net weight and grind are fixed once created, so earlier receipts and packaging stay meaningful.
public record UpdateProductRequest(
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than zero")
        @Digits(integer = 13, fraction = 2, message = "Price must have at most 13 integer digits and 2 decimal places")
        BigDecimal price,
        @NotNull(message = "Active is required")
        Boolean active,
        // Optional; empty keeps the current packaging cost.
        @DecimalMin(value = "0", message = "Packaging cost cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Packaging cost must have at most 13 integer digits and 2 decimal places")
        BigDecimal packagingCostPerPcs
) {

    public UpdateProductRequest(BigDecimal price, Boolean active) {
        this(price, active, null);
    }
}
