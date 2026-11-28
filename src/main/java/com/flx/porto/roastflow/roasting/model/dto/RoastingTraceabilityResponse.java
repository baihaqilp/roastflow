package com.flx.porto.roastflow.roasting.model.dto;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;

public record RoastingTraceabilityResponse(RoastingBatchResponse roastingBatch, GreenBeanTraceResponse greenBean) {
}
