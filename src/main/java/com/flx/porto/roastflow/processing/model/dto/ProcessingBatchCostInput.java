package com.flx.porto.roastflow.processing.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;

import java.math.BigDecimal;
import java.util.UUID;

public record ProcessingBatchCostInput(UUID batchId, String batchCode, UUID cherryLotId, BigDecimal inputWeightKg,
                                       BigDecimal outputGreenBeanKg, ProcessingStatus status) {

    public static ProcessingBatchCostInput from(ProcessingBatch batch) {
        return new ProcessingBatchCostInput(batch.getId(), batch.getBatchCode(), batch.getCherryLot().getId(),
                batch.getInputWeightKg(), batch.getOutputGreenBeanKg(), batch.getStatus());
    }
}
