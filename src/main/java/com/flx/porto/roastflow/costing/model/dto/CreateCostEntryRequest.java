package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.costing.common.CostCategory;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateCostEntryRequest(
        @NotNull(message = "Target type is required")
        CostTargetType targetType,
        @NotNull(message = "Target is required")
        UUID targetId,
        @NotNull(message = "Category is required")
        CostCategory category,
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Digits(integer = 13, fraction = 2, message = "Amount must have at most 13 integer digits and 2 decimal places")
        BigDecimal amount,
        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
