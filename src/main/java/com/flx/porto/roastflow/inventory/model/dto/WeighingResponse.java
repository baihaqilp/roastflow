package com.flx.porto.roastflow.inventory.model.dto;

import com.flx.porto.roastflow.inventory.common.AdjustmentReason;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// differenceKg = measured − recorded; negative means the lot weighed less than the books said.
public record WeighingResponse(
        UUID id,
        UUID lotId,
        LocalDate weighedDate,
        BigDecimal recordedWeightKg,
        BigDecimal measuredWeightKg,
        BigDecimal differenceKg,
        AdjustmentReason reason,
        String notes
) {
}
