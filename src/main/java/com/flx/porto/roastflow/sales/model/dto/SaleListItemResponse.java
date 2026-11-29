package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.Sale;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

// List rows without lines, so a page of sales is one query.
public record SaleListItemResponse(UUID id, String code, SaleChannel channel, SaleStatus status, LocalDate saleDate,
                                   String customerName, BigDecimal total, PaymentMethod paymentMethod, OffsetDateTime createdAt) {

    public static SaleListItemResponse from(Sale sale) {
        return new SaleListItemResponse(sale.getId(), sale.getCode(), sale.getChannel(), sale.getStatus(), sale.getSaleDate(),
                sale.getCustomerName(), sale.getTotal(), sale.getPaymentMethod(), sale.getCreatedAt());
    }
}
