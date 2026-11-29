package com.flx.porto.roastflow.sales.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SetBulkPriceRequest(
        @NotNull(message = "Price per kg is required")
        @DecimalMin(value = "0.01", message = "Price per kg must be greater than zero")
        @Digits(integer = 13, fraction = 2, message = "Price per kg must have at most 13 integer digits and 2 decimal places")
        BigDecimal pricePerKg
) {
}
