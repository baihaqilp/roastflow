package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.SaleLine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// One receipt line with the sale totals needed to share out its discount, and the exact stock it took.
public record SoldLineCostInput(UUID saleId, String saleCode, LocalDate saleDate, SaleStatus saleStatus, int lineNo,
                                SaleLineType lineType, UUID sourceId, String description, BigDecimal quantity,
                                BigDecimal lineAmount, BigDecimal saleSubtotal, BigDecimal saleDiscount,
                                List<SoldAllocationCostInput> allocations) {

    public record SoldAllocationCostInput(InventoryLotType lotType, UUID lotId, Integer pcs, BigDecimal quantityKg) {
    }

    public static SoldLineCostInput from(SaleLine line) {
        return new SoldLineCostInput(line.getSale().getId(), line.getSale().getCode(), line.getSale().getSaleDate(),
                line.getSale().getStatus(), line.getLineNo(), line.getLineType(), line.getSourceId(), line.getDescription(),
                line.getQuantity(), line.getLineAmount(), line.getSale().getSubtotal(), line.getSale().getDiscount(),
                line.getAllocations().stream()
                        .map(a -> new SoldAllocationCostInput(a.getLotType(), a.getLotId(), a.getPcs(), a.getQuantityKg()))
                        .toList());
    }
}
