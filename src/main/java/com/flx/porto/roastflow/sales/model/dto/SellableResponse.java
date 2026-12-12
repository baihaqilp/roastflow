package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// Everything a cashier may sell right now, with its sale price; never purchase prices or suppliers (ADR-031).
public record SellableResponse(List<SellableProduct> products, List<SellableLot> lots) {

    public record SellableProduct(UUID productId, String name, int netWeightG, Grind grind, BigDecimal price, long availablePcs) {
    }

    // grade is set for green bean only, so the cashier can tell reject (DEFECT) from GOOD.
    public record SellableLot(BulkLotType lotType, UUID lotId, String lotCode, GreenBeanGrade grade, BigDecimal pricePerKg,
                               BigDecimal remainingKg) {
    }
}
