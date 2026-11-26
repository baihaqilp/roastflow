package com.flx.porto.roastflow.processing.model.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record StartDryingRequest(

        @NotNull
        LocalDate dryingStartDate
) {
}
