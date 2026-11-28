package com.flx.porto.roastflow.processing.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CancelProcessingBatchRequest(

        @NotNull(message = "Canceled date is required")
        @PastOrPresent(message = "Canceled date cannot be in the future")
        LocalDate canceledDate,

        @NotBlank(message = "Cancellation reason is required")
        @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
        String reason
) {
}
