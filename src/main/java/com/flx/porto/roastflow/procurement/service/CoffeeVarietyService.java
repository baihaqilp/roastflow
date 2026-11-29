package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CoffeeVarietyResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;

import java.util.UUID;

public interface CoffeeVarietyService {
    CoffeeVarietyResponse create(CreateCoffeeVarietyRequest request);

    PageResponse<CoffeeVarietyResponse> findAll(PageQuery query);

    CoffeeVarietyResponse findById(UUID id);
}
