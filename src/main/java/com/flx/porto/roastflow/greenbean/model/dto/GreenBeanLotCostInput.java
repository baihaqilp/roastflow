package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;

import java.math.BigDecimal;
import java.util.UUID;

// Exactly one source id is set, as in green_bean_lots: a processing batch, a direct purchase, or a sorting.
public record GreenBeanLotCostInput(UUID lotId, String lotCode, GreenBeanGrade grade, UUID processingBatchId, UUID purchaseId,
                                    UUID sourceSortingId, BigDecimal initialWeightKg) {

    public static GreenBeanLotCostInput from(GreenBeanLot lot) {
        return new GreenBeanLotCostInput(lot.getId(), lot.getLotCode(), lot.getGrade(),
                lot.getProcessingBatch() == null ? null : lot.getProcessingBatch().getId(),
                lot.getPurchase() == null ? null : lot.getPurchase().getId(),
                lot.getSourceSorting() == null ? null : lot.getSourceSorting().getId(),
                lot.getInitialWeightKg());
    }
}
