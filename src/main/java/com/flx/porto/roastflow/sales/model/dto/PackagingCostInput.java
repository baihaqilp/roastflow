package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.model.PackagingRun;

import java.math.BigDecimal;
import java.util.UUID;

// The product's packaging cost is read as it is now, so a later price change also reprices earlier runs (ADR-033).
public record PackagingCostInput(UUID runId, String code, UUID productId, String productName, UUID roastedLotId,
                                 BigDecimal roastedUsedKg, int pcs, BigDecimal packagingCostPerPcs) {

    public static PackagingCostInput from(PackagingRun run) {
        return new PackagingCostInput(run.getId(), run.getCode(), run.getProduct().getId(), run.getProduct().getName(),
                run.getRoastedCoffeeLotId(), run.getRoastedUsedKg(), run.getPcs(), run.getProduct().getPackagingCostPerPcs());
    }
}
