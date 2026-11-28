package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;

import java.math.BigDecimal;
import java.util.Optional;

// Turns a scale reading into the ledger entry it requires, so every lot type adjusts the same way.
public final class StockAdjustment {

    private StockAdjustment() {
    }

    public static Optional<InventoryTransactionType> typeFor(BigDecimal recordedKg, BigDecimal measuredKg) {
        int comparison = measuredKg.compareTo(recordedKg);
        if (comparison == 0) {
            return Optional.empty();
        }
        return Optional.of(comparison > 0 ? InventoryTransactionType.ADJUSTMENT_IN : InventoryTransactionType.ADJUSTMENT_OUT);
    }
}
