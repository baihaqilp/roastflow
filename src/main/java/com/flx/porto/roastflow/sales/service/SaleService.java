package com.flx.porto.roastflow.sales.service;

import java.util.List;
import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateOrderRequest;
import com.flx.porto.roastflow.sales.model.dto.PaySaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleListItemResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.model.dto.SellableResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface SaleService {

    SaleResponse create(CreateSaleRequest request);

    SaleResponse createOrder(CreateOrderRequest request);

    SaleResponse pay(UUID id, PaySaleRequest request);

    SaleResponse complete(UUID id);

    SaleResponse cancel(UUID id, CancelSaleRequest request);

    SaleResponse findById(UUID id);

    PageResponse<SaleListItemResponse> findAll(PageQuery query, LocalDate date, SaleChannel channel, SaleStatus status);

    SellableResponse findSellable();

    SaleSummaryResponse summarize(LocalDate from, LocalDate to);

    // Receipt lines for costing (ADR-033): one sale whatever its status, or the kept (not canceled) sales of a period or of all time.
    List<SoldLineCostInput> findSoldLines(UUID saleId);

    List<SoldLineCostInput> findKeptSoldLines(LocalDate from, LocalDate to);

    List<SoldLineCostInput> findAllKeptSoldLines();
}
