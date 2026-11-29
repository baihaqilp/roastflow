package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.common.PackagingRunStatus;
import com.flx.porto.roastflow.sales.model.PackagingRun;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// No sale price: roasting operators read this too, and prices stay with the owner (ADR-031).
public record PackagingRunResponse(
        UUID id,
        String code,
        UUID productId,
        String productName,
        int netWeightG,
        Grind grind,
        UUID roastedCoffeeLotId,
        String roastingBatchCode,
        LocalDate packedDate,
        int pcs,
        int remainingPcs,
        BigDecimal packedWeightKg,
        BigDecimal roastedUsedKg,
        BigDecimal packagingLossKg,
        PackagingRunStatus status,
        OffsetDateTime createdAt
) {

    public static PackagingRunResponse from(PackagingRun run, String roastingBatchCode) {
        return new PackagingRunResponse(run.getId(), run.getCode(), run.getProduct().getId(), run.getProduct().getName(),
                run.getProduct().getNetWeightG(), run.getProduct().getGrind(), run.getRoastedCoffeeLotId(), roastingBatchCode,
                run.getPackedDate(), run.getPcs(), run.getRemainingPcs(), run.getPackedWeightKg(), run.getRoastedUsedKg(),
                run.getPackagingLossKg(), run.getStatus(), run.getCreatedAt());
    }
}
