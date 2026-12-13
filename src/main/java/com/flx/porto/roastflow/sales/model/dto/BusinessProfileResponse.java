package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.model.BusinessProfile;

import java.time.OffsetDateTime;

// Every field is null until the owner fills the profile, so an invoice can still be shown with a warning.
public record BusinessProfileResponse(String businessName, String address, String phone, String email, String bankName,
                                      String bankAccountNumber, String bankAccountHolder, String invoiceNotes,
                                      OffsetDateTime updatedAt) {

    public static BusinessProfileResponse empty() {
        return new BusinessProfileResponse(null, null, null, null, null, null, null, null, null);
    }

    public static BusinessProfileResponse from(BusinessProfile profile) {
        return new BusinessProfileResponse(profile.getBusinessName(), profile.getAddress(), profile.getPhone(), profile.getEmail(),
                profile.getBankName(), profile.getBankAccountNumber(), profile.getBankAccountHolder(), profile.getInvoiceNotes(),
                profile.getUpdatedAt());
    }
}
