package com.flx.porto.roastflow.roasting.model.dto;

import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;

import java.math.BigDecimal;
import java.util.UUID;

// Cost extras are entered against the roasting batch, so both ids travel together.
public record RoastedLotCostInput(UUID roastedLotId, UUID roastingBatchId, String batchCode, UUID greenBeanLotId,
                                  BigDecimal inputWeightKg, BigDecimal outputWeightKg) {

    public static RoastedLotCostInput from(RoastedCoffeeLot lot) {
        return new RoastedLotCostInput(lot.getId(), lot.getRoastingBatch().getId(), lot.getRoastingBatch().getBatchCode(),
                lot.getRoastingBatch().getGreenBeanLot().getId(), lot.getRoastingBatch().getInputWeightKg(),
                lot.getRoastingBatch().getOutputWeightKg());
    }
}
