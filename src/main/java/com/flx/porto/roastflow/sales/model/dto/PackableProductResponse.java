package com.flx.porto.roastflow.sales.model.dto;

import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.model.Product;

import java.util.UUID;

// What the packaging form needs to pick a product, without the sale price.
public record PackableProductResponse(UUID id, String name, int netWeightG, Grind grind) {

    public static PackableProductResponse from(Product product) {
        return new PackableProductResponse(product.getId(), product.getName(), product.getNetWeightG(), product.getGrind());
    }
}
