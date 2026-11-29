package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.model.BulkPrice;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record BulkPriceResponse(BulkLotType lotType, UUID lotId, BigDecimal pricePerKg, OffsetDateTime updatedAt) {

    public static BulkPriceResponse from(BulkPrice price) {
        return new BulkPriceResponse(price.getLotType(), price.getLotId(), price.getPricePerKg(), price.getUpdatedAt());
    }
}
