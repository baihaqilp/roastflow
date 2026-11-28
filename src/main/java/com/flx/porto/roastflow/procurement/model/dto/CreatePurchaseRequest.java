package com.flx.porto.roastflow.procurement.model.dto;

import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreatePurchaseRequest(

        @NotNull(message = "Supplier ID is required")
        UUID supplierId,

        @NotNull(message = "Farm ID is required")
        UUID farmId,

        @NotNull(message = "Coffee variety ID is required")
        UUID varietyId,

        @NotNull(message = "Purchase date is required")
        @PastOrPresent(message = "Purchase date cannot be in the future")
        LocalDate purchaseDate,

        @NotNull(message = "Price per kg is required")
        @DecimalMin(
                value = "0.01",
                message = "Price per kg must be greater than zero"
        )
        @Digits(integer = 13, fraction = 2, message = "Price per kg must have at most 13 integer digits and 2 decimal places")
        BigDecimal pricePerKg,

        @NotNull(message = "Total weight is required")
        @DecimalMin(
                value = "0.001",
                message = "Total weight must be greater than zero"
        )
        @Digits(integer = 12, fraction = 3, message = "Total weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal totalWeightKg,

        // Optional for backward compatibility; omitted means a cherry purchase.
        PurchaseCommodity commodity

) {

    public CreatePurchaseRequest(
            UUID supplierId,
            UUID farmId,
            UUID varietyId,
            LocalDate purchaseDate,
            BigDecimal pricePerKg,
            BigDecimal totalWeightKg
    ) {
        this(supplierId, farmId, varietyId, purchaseDate, pricePerKg, totalWeightKg, null);
    }

    public PurchaseCommodity commodityOrDefault() {
        return commodity == null ? PurchaseCommodity.CHERRY : commodity;
    }
}