package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.model.Product;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ProductResponse(UUID id, String name, int netWeightG, Grind grind, BigDecimal price, boolean active,
                              OffsetDateTime updatedAt) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getNetWeightG(), product.getGrind(),
                product.getPrice(), product.isActive(), product.getUpdatedAt());
    }
}
