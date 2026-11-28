package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.model.GreenBeanSorting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GreenBeanSortingResponse(
        UUID id,
        UUID sourceLotId,
        LocalDate sortedDate,
        BigDecimal inputWeightKg,
        BigDecimal goodWeightKg,
        BigDecimal defectWeightKg,
        BigDecimal unaccountedWeightKg,
        UUID goodLotId,
        UUID defectLotId,
        String notes
) {

    public static GreenBeanSortingResponse from(GreenBeanSorting sorting, UUID goodLotId, UUID defectLotId) {
        return new GreenBeanSortingResponse(
                sorting.getId(),
                sorting.getSourceLot().getId(),
                sorting.getSortedDate(),
                sorting.getInputWeightKg(),
                sorting.getGoodWeightKg(),
                sorting.getDefectWeightKg(),
                sorting.getUnaccountedWeightKg(),
                goodLotId,
                defectLotId,
                sorting.getNotes()
        );
    }
}
