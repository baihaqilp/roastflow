package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.sales.common.SaleLineType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// sourceId is the product for packaged lines and the lot for bulk lines, as on the receipt.
public record ProductProfitReport(LocalDate from, LocalDate to, List<ProductProfit> rows, BigDecimal revenue, BigDecimal cost,
                                  BigDecimal profit, BigDecimal marginPercent) {

    public record ProductProfit(SaleLineType lineType, UUID sourceId, String description, BigDecimal quantity,
                                BigDecimal revenue, BigDecimal cost, BigDecimal profit, BigDecimal marginPercent) {
    }
}
