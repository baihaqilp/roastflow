package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;

import java.util.List;
import java.util.UUID;

public interface PurchaseService {

    PurchaseResponse create(CreatePurchaseRequest request);

    PageResponse<PurchaseResponse> findAll(PageQuery query);

    PurchaseResponse findById(UUID id);

    // Locks a GREEN_BEAN purchase so the caller can sum its existing lots without a stale read.
    Purchase lockGreenBeanPurchaseForAllocation(UUID purchaseId);

    // Oldest first, for forward traceability of a farm.
    List<PurchaseResponse> findByFarmId(UUID farmId);

    // Every purchase with its price, read in one query for costing (ADR-033).
    List<PurchaseCostInput> findCostInputs();
}
