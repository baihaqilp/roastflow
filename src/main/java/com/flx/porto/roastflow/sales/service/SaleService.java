package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleListItemResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.model.dto.SellableResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface SaleService {

    SaleResponse create(CreateSaleRequest request);

    SaleResponse cancel(UUID id, CancelSaleRequest request);

    SaleResponse findById(UUID id);

    PageResponse<SaleListItemResponse> findAll(PageQuery query, LocalDate date);

    SellableResponse findSellable();

    SaleSummaryResponse summarize(LocalDate from, LocalDate to);
}
