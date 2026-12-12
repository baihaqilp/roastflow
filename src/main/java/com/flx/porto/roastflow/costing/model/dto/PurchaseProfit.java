package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// Revenue and cost of everything sold so far that came from this purchase; stock still on hand is not counted.
public record PurchaseProfit(UUID purchaseId, LocalDate purchaseDate, String supplierName, PurchaseCommodity commodity,
                             BigDecimal totalWeightKg, BigDecimal purchaseAmount, BigDecimal revenue, BigDecimal cost,
                             BigDecimal profit, BigDecimal marginPercent) {
}
