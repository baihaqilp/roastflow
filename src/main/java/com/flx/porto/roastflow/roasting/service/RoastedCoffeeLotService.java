package com.flx.porto.roastflow.roasting.service;

import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;

import java.util.List;
import java.util.UUID;

public interface RoastedCoffeeLotService {

    WeighingResponse recordWeighing(UUID lotId, RecordWeighingRequest request);

    List<WeighingResponse> findWeighings(UUID lotId);
}
