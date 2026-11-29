package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.SaleLineType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

// sourceId is the product for PACKAGED and the chosen lot for loose lines; quantity is pieces or kg accordingly.
public record SaleLineRequest(
        @NotNull(message = "Line type is required")
        SaleLineType lineType,
        @NotNull(message = "Product or lot is required")
        UUID sourceId,
        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.001", message = "Quantity must be greater than zero")
        @Digits(integer = 12, fraction = 3, message = "Quantity must have at most 12 integer digits and 3 decimal places")
        BigDecimal quantity
) {
}
