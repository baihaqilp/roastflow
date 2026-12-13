package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.Sale;
import com.flx.porto.roastflow.sales.model.SaleLine;
import com.flx.porto.roastflow.sales.model.SaleLineAllocation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SaleResponse(
        UUID id,
        String code,
        SaleChannel channel,
        SaleStatus status,
        LocalDate saleDate,
        String customerName,
        String customerPhone,
        String customerAddress,
        LocalDate dueDate,
        String purchaseOrderRef,
        List<SaleLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal discount,
        String discountReason,
        BigDecimal shippingFee,
        BigDecimal total,
        PaymentMethod paymentMethod,
        BigDecimal cashReceived,
        BigDecimal changeDue,
        LocalDate canceledDate,
        String cancellationReason,
        OffsetDateTime createdAt
) {

    public record SaleLineResponse(int lineNo, SaleLineType lineType, UUID sourceId, String description, BigDecimal quantity,
                                   BigDecimal unitPrice, BigDecimal lineAmount, List<SaleAllocationResponse> allocations) {
    }

    // Where the goods came from: the packaging run or loose lot, which leads back to the roast and the farm.
    public record SaleAllocationResponse(InventoryLotType lotType, UUID lotId, String lotCode, Integer pcs, BigDecimal quantityKg) {
    }

    public static SaleResponse from(Sale sale) {
        return new SaleResponse(sale.getId(), sale.getCode(), sale.getChannel(), sale.getStatus(), sale.getSaleDate(),
                sale.getCustomerName(), sale.getCustomerPhone(), sale.getCustomerAddress(), sale.getDueDate(), sale.getPurchaseOrderRef(),
                sale.getLines().stream().map(SaleResponse::line).toList(),
                sale.getSubtotal(), sale.getDiscount(), sale.getDiscountReason(), sale.getShippingFee(), sale.getTotal(),
                sale.getPaymentMethod(), sale.getCashReceived(), sale.getChangeDue(), sale.getCanceledDate(),
                sale.getCancellationReason(), sale.getCreatedAt());
    }

    private static SaleLineResponse line(SaleLine line) {
        return new SaleLineResponse(line.getLineNo(), line.getLineType(), line.getSourceId(), line.getDescription(), line.getQuantity(),
                line.getUnitPrice(), line.getLineAmount(), line.getAllocations().stream().map(SaleResponse::allocation).toList());
    }

    private static SaleAllocationResponse allocation(SaleLineAllocation allocation) {
        return new SaleAllocationResponse(allocation.getLotType(), allocation.getLotId(), allocation.getLotCode(), allocation.getPcs(),
                allocation.getQuantityKg());
    }
}
