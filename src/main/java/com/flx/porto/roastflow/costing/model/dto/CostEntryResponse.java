package com.flx.porto.roastflow.costing.model.dto;

import com.flx.porto.roastflow.costing.common.CostCategory;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.CostEntry;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CostEntryResponse(UUID id, CostTargetType targetType, UUID targetId, CostCategory category, BigDecimal amount,
                                String notes, OffsetDateTime createdAt) {

    public static CostEntryResponse from(CostEntry entry) {
        return new CostEntryResponse(entry.getId(), entry.getTargetType(), entry.getTargetId(), entry.getCategory(),
                entry.getAmount(), entry.getNotes(), entry.getCreatedAt());
    }
}
