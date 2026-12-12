package com.flx.porto.roastflow.procurement.model.dto;

import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.Purchase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// What costing needs from a purchase: the price per kg is where every lot's cost starts (ADR-033).
public record PurchaseCostInput(UUID purchaseId, LocalDate purchaseDate, String supplierName, PurchaseCommodity commodity,
                                BigDecimal pricePerKg, BigDecimal totalWeightKg) {

    public static PurchaseCostInput from(Purchase purchase) {
        return new PurchaseCostInput(purchase.getId(), purchase.getPurchaseDate(), purchase.getSupplier().getName(),
                purchase.getCommodity(), purchase.getPricePerKg(), purchase.getTotalWeightKg());
    }
}
