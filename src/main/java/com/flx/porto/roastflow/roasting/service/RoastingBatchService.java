package com.flx.porto.roastflow.roasting.service;

import com.flx.porto.roastflow.roasting.model.dto.RoastedLotCostInput;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastingTraceabilityResponse;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RoastingBatchService {

    RoastingBatchResponse create(CreateRoastingBatchRequest request);

    PageResponse<RoastingBatchResponse> findAll(PageQuery query);

    RoastingBatchResponse findById(UUID id);

    RoastingTraceabilityResponse trace(UUID id);

    List<RoastingBatchResponse> findByGreenBeanLotIds(Collection<UUID> greenBeanLotIds);

    List<RoastedLotCostInput> findCostInputs();
}
