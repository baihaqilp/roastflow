package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.model.GreenBeanSorting;

import java.math.BigDecimal;
import java.util.UUID;

public record SortingCostInput(UUID sortingId, UUID sourceLotId, BigDecimal inputWeightKg, BigDecimal goodWeightKg) {

    public static SortingCostInput from(GreenBeanSorting sorting) {
        return new SortingCostInput(sorting.getId(), sorting.getSourceLot().getId(), sorting.getInputWeightKg(), sorting.getGoodWeightKg());
    }
}
