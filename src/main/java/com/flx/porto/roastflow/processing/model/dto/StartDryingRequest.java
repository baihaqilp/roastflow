package com.flx.porto.roastflow.processing.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public record StartDryingRequest(

        @NotNull
        @PastOrPresent(message = "Drying start date cannot be in the future")
        LocalDate dryingStartDate
) {
}
