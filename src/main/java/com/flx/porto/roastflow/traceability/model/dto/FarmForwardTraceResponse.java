package com.flx.porto.roastflow.traceability.model.dto;

import java.util.List;
import java.util.UUID;

public record FarmForwardTraceResponse(
        UUID farmId,
        String farmName,
        String farmOrigin,
        List<PurchaseForwardTraceResponse> purchases,
        ForwardTraceSummary summary
) {
}
