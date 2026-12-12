package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.Grind;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must not exceed 100 characters")
        String name,
        @NotNull(message = "Net weight is required")
        @Min(value = 1, message = "Net weight must be at least 1 g")
        @Max(value = 100000, message = "Net weight must not exceed 100000 g")
        Integer netWeightG,
        @NotNull(message = "Grind is required")
        Grind grind,
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than zero")
        @Digits(integer = 13, fraction = 2, message = "Price must have at most 13 integer digits and 2 decimal places")
        BigDecimal price,
        // Optional; empty means no packaging cost (ADR-033).
        @DecimalMin(value = "0", message = "Packaging cost cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Packaging cost must have at most 13 integer digits and 2 decimal places")
        BigDecimal packagingCostPerPcs
) {

    public CreateProductRequest(String name, Integer netWeightG, Grind grind, BigDecimal price) {
        this(name, netWeightG, grind, price, null);
    }
}
