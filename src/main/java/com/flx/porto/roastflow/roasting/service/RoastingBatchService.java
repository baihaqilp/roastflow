package com.flx.porto.roastflow.roasting.service;

import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;

import java.util.List;
import java.util.UUID;

public interface RoastingBatchService {

    RoastingBatchResponse create(CreateRoastingBatchRequest request);

    List<RoastingBatchResponse> findAll();

    RoastingBatchResponse findById(UUID id);
}
