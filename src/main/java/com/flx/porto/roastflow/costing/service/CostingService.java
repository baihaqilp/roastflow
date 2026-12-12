package com.flx.porto.roastflow.costing.service;

import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.CreateCostEntryRequest;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;

import java.util.List;
import java.util.UUID;

public interface CostingService {

    CostEntryResponse addEntry(CreateCostEntryRequest request);

    List<CostEntryResponse> findEntries(CostTargetType targetType, UUID targetId);

    void deleteEntry(UUID id);

    SaleCostingResponse costSale(UUID saleId);
}
