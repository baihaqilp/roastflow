package com.flx.porto.roastflow.procurement.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateCherryLotRequest(

        @NotNull
        UUID purchaseId,

        // Empty: generated from the CHERRY_LOT code format (ADR-030).
        @Size(max = 50, message = "Lot code must not exceed 50 characters")
        String lotCode,

        @NotNull
        @DecimalMin(
                value = "0.001",
                message = "Initial weight must be greater than zero"
        )
        @Digits(integer = 12, fraction = 3, message = "Initial weight must have at most 12 integer digits and 3 decimal places")
        BigDecimal initialWeightKg
) {
}