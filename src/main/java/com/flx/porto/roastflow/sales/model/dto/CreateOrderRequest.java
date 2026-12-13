package com.flx.porto.roastflow.sales.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// No payment here: an order is recorded first and marked paid when the money arrives.
public record CreateOrderRequest(
        @NotNull(message = "Order date is required")
        @PastOrPresent(message = "Order date cannot be in the future")
        LocalDate saleDate,
        @NotEmpty(message = "An order needs at least one line")
        @Size(max = 50, message = "An order may have at most 50 lines")
        List<@Valid @NotNull SaleLineRequest> lines,
        @DecimalMin(value = "0", message = "Discount cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Discount must have at most 13 integer digits and 2 decimal places")
        BigDecimal discount,
        @Size(max = 200, message = "Discount reason must not exceed 200 characters")
        String discountReason,
        @DecimalMin(value = "0", message = "Shipping fee cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Shipping fee must have at most 13 integer digits and 2 decimal places")
        BigDecimal shippingFee,
        @NotBlank(message = "Customer name is required")
        @Size(max = 100, message = "Customer name must not exceed 100 characters")
        String customerName,
        @NotBlank(message = "Customer phone is required")
        @Size(max = 30, message = "Customer phone must not exceed 30 characters")
        @Pattern(regexp = "[0-9+()\\- ]+", message = "Customer phone may only contain digits, spaces, +, - and brackets")
        String customerPhone,
        @Size(max = 500, message = "Customer address must not exceed 500 characters")
        String customerAddress,
        LocalDate dueDate,
        @Size(max = 100, message = "Purchase order reference must not exceed 100 characters")
        String purchaseOrderRef
) {
}
