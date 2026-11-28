package com.flx.porto.roastflow.roasting.model.dto;

import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;
import com.flx.porto.roastflow.roasting.model.RoastingBatch;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record RoastingBatchResponse(
        UUID id,
        String batchCode,
        UUID greenBeanLotId,
        LocalDate roastDate,
        BigDecimal inputWeightKg,
        BigDecimal outputWeightKg,
        BigDecimal roastLossKg,
        BigDecimal roastLossPercent,
        RoastLevel roastLevel,
        String profileNotes,
        UUID roastedCoffeeLotId,
        BigDecimal roastedRemainingWeightKg,
        OffsetDateTime createdAt
) {

    public static RoastingBatchResponse from(RoastingBatch batch, RoastedCoffeeLot roastedLot) {
        return new RoastingBatchResponse(
                batch.getId(),
                batch.getBatchCode(),
                batch.getGreenBeanLot().getId(),
                batch.getRoastDate(),
                batch.getInputWeightKg(),
                batch.getOutputWeightKg(),
                batch.getRoastLossKg(),
                batch.getRoastLossPercent(),
                batch.getRoastLevel(),
                batch.getProfileNotes(),
                roastedLot.getId(),
                roastedLot.getRemainingWeightKg(),
                batch.getCreatedAt()
        );
    }
}
