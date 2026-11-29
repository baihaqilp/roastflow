package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CoffeeVarietyResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;

import java.util.UUID;

public interface CoffeeVarietyService {
    CoffeeVarietyResponse create(CreateCoffeeVarietyRequest request);

    PageResponse<CoffeeVarietyResponse> findAll(PageQuery query);

    // Blank search means no filter; used by the pickers so they are not limited to one page.
    PageResponse<CoffeeVarietyResponse> findAll(PageQuery query, String nameContains);

    CoffeeVarietyResponse findById(UUID id);
}
