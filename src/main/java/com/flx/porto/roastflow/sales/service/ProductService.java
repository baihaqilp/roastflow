package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateProductRequest;

import java.util.UUID;

public interface ProductService {

    ProductResponse create(CreateProductRequest request);

    PageResponse<ProductResponse> findAll(PageQuery query);

    ProductResponse findById(UUID id);

    ProductResponse update(UUID id, UpdateProductRequest request);
}
