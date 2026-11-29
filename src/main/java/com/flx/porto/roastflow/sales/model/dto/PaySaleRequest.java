package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PaySaleRequest(
        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,
        @DecimalMin(value = "0", message = "Cash received cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Cash received must have at most 13 integer digits and 2 decimal places")
        BigDecimal cashReceived
) {
}
