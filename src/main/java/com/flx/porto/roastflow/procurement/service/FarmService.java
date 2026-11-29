package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.FarmResponse;

import java.util.UUID;

public interface FarmService {

    FarmResponse create(CreateFarmRequest request);

    PageResponse<FarmResponse> findAll(PageQuery query);

    // Blank search means no filter; used by the pickers so they are not limited to one page.
    PageResponse<FarmResponse> findAll(PageQuery query, String nameContains);

    FarmResponse findById(UUID id);
}
