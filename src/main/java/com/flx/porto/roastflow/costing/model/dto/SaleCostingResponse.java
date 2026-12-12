package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.sales.common.SaleStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

// Computed from today's data, so a cost entered after the sale changes this answer (owner's choice, ADR-033).
public record SaleCostingResponse(UUID saleId, String saleCode, SaleStatus status, List<LineCosting> lines, BigDecimal revenue,
                                  BigDecimal cost, BigDecimal profit, BigDecimal marginPercent) {

    public record LineCosting(int lineNo, String description, BigDecimal quantity, BigDecimal revenue, BigDecimal cost,
                              BigDecimal profit) {
    }
}
