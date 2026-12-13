package com.flx.porto.roastflow.sales.model.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateBusinessProfileRequest(
        @NotBlank(message = "Business name is required")
        @Size(max = 100, message = "Business name must not exceed 100 characters")
        String businessName,
        @Size(max = 500, message = "Address must not exceed 500 characters")
        String address,
        @Size(max = 30, message = "Phone must not exceed 30 characters")
        @Pattern(regexp = "[0-9+()\\- ]*", message = "Phone may only contain digits, spaces, +, - and brackets")
        String phone,
        @Size(max = 100, message = "Email must not exceed 100 characters")
        @Email(message = "Email must be a valid address")
        String email,
        @Size(max = 100, message = "Bank name must not exceed 100 characters")
        String bankName,
        @Size(max = 50, message = "Bank account number must not exceed 50 characters")
        String bankAccountNumber,
        @Size(max = 100, message = "Bank account holder must not exceed 100 characters")
        String bankAccountHolder,
        @Size(max = 1000, message = "Invoice notes must not exceed 1000 characters")
        String invoiceNotes
) {
}
