package com.flx.porto.roastflow.inventory.model.dto;

import java.util.List;

public record ReconciliationResponse(
        int checkedLots,
        int mismatchCount,
        List<LotMismatch> mismatches
) {
}
