package com.flx.porto.roastflow.inventory.model.dto;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;

import java.math.BigDecimal;
import java.util.UUID;

// stockRemainingKg is null when the ledger mentions a lot no module owns; ledgerBalanceKg is 0 when a lot has no entries.
public record LotMismatch(
        UUID lotId,
        InventoryLotType lotType,
        String lotCode,
        BigDecimal stockRemainingKg,
        BigDecimal ledgerBalanceKg,
        BigDecimal differenceKg
) {
}
