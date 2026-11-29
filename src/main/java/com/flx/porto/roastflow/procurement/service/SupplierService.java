package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.SupplierResponse;

import java.util.UUID;

public interface SupplierService {

    SupplierResponse create(CreateSupplierRequest request);

    PageResponse<SupplierResponse> findAll(PageQuery query);

    SupplierResponse findById(UUID id);
}
