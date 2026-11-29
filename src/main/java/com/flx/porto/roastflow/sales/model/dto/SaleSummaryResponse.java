package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// Canceled sales are left out; they stay visible in the sales list with their reason.
public record SaleSummaryResponse(LocalDate from, LocalDate to, long saleCount, BigDecimal total, List<SaleDay> days) {

    public record SaleDay(LocalDate date, long saleCount, BigDecimal total, Map<PaymentMethod, BigDecimal> totalByMethod) {
    }
}
