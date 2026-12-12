package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.costing.common.CostStage;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PurchaseCostingResponse(PurchaseProfit purchase, List<StageCost> stages) {

    /**
     * One lot or batch derived from the purchase, parents before children. quantity is kg out, or pcs for packaging;
     * addedCost is the batch's own costs, or the pouch per pcs; costPerUnit is null while a batch has no output yet.
     */
    public record StageCost(CostStage stage, UUID id, String code, String detail, int depth, BigDecimal quantity,
                            BigDecimal addedCost, BigDecimal costPerUnit) {
    }
}
