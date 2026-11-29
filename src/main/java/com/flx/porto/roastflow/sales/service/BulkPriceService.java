package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.model.dto.BulkPriceResponse;

import java.math.BigDecimal;
import java.util.UUID;

public interface BulkPriceService {

    BulkPriceResponse set(BulkLotType lotType, UUID lotId, BigDecimal pricePerKg);

    void remove(BulkLotType lotType, UUID lotId);

    PageResponse<BulkPriceResponse> findAll(PageQuery query);
}
