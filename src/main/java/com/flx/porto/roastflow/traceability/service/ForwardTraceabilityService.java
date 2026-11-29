package com.flx.porto.roastflow.traceability.service;

import com.flx.porto.roastflow.traceability.model.dto.FarmForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse;

import java.util.UUID;

public interface ForwardTraceabilityService {

    PurchaseForwardTraceResponse tracePurchase(UUID purchaseId);

    FarmForwardTraceResponse traceFarm(UUID farmId);
}
