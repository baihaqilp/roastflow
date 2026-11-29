package com.flx.porto.roastflow.traceability.model.dto;

import java.math.BigDecimal;
import java.util.List;

// Measured totals only: green bean that entered stock and roasted coffee produced from it.
public record ForwardTraceSummary(
        BigDecimal greenBeanIntoStockKg,
        int roastingBatchCount,
        BigDecimal roastedOutputKg,
        List<String> roastingBatchCodes
) {
}
