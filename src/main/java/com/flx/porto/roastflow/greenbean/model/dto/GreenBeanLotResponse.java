package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record GreenBeanLotResponse(
        UUID id,
        UUID processingBatchId,
        UUID purchaseId,
        UUID sourceSortingId,
        ProcessingMethod processingMethod,
        GreenBeanGrade grade,
        String lotCode,
        BigDecimal initialWeightKg,
        BigDecimal remainingWeightKg,
        LocalDate hullingDate,
        LocalDate restingEndDate,
        GreenBeanLotStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static GreenBeanLotResponse from(GreenBeanLot lot) {
        return new GreenBeanLotResponse(
                lot.getId(),
                lot.getProcessingBatch() != null ? lot.getProcessingBatch().getId() : null,
                lot.getPurchase() != null ? lot.getPurchase().getId() : null,
                lot.getSourceSorting() != null ? lot.getSourceSorting().getId() : null,
                lot.getProcessingMethod(),
                lot.getGrade(),
                lot.getLotCode(),
                lot.getInitialWeightKg(),
                lot.getRemainingWeightKg(),
                lot.getHullingDate(),
                lot.getRestingEndDate(),
                lot.getStatus(),
                lot.getCreatedAt(),
                lot.getUpdatedAt()
        );
    }
}
