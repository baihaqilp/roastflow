package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.sales.model.dto.PackagingCostInput;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.PackableProductResponse;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;

import java.util.List;
import java.util.UUID;

public interface PackagingService {

    PackagingRunResponse create(CreatePackagingRunRequest request);

    PageResponse<PackagingRunResponse> findAll(PageQuery query);

    PackagingRunResponse findById(UUID id);

    List<PackableProductResponse> findPackableProducts();

    List<PackagingCostInput> findCostInputs();
}
