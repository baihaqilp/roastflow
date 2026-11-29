package com.flx.porto.roastflow.roasting.model.dto;

import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;

import java.math.BigDecimal;
import java.util.UUID;

// Read contract for other modules (sales); the roasted lot itself stays inside roasting (ADR-012).
public record RoastedCoffeeLotSummary(UUID id, String batchCode, BigDecimal remainingWeightKg, RoastedCoffeeLotStatus status) {

    public static RoastedCoffeeLotSummary from(RoastedCoffeeLot lot) {
        return new RoastedCoffeeLotSummary(lot.getId(), lot.getRoastingBatch().getBatchCode(), lot.getRemainingWeightKg(), lot.getStatus());
    }
}
