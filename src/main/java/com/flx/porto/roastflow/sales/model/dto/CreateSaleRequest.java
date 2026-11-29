package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreateSaleRequest(
        @NotNull(message = "Sale date is required")
        @PastOrPresent(message = "Sale date cannot be in the future")
        LocalDate saleDate,
        @NotEmpty(message = "A sale needs at least one line")
        @Size(max = 50, message = "A sale may have at most 50 lines")
        List<@Valid @NotNull SaleLineRequest> lines,
        @DecimalMin(value = "0", message = "Discount cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Discount must have at most 13 integer digits and 2 decimal places")
        BigDecimal discount,
        @Size(max = 200, message = "Discount reason must not exceed 200 characters")
        String discountReason,
        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,
        @DecimalMin(value = "0", message = "Cash received cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Cash received must have at most 13 integer digits and 2 decimal places")
        BigDecimal cashReceived
) {
}
