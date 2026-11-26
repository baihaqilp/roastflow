package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;

import java.math.BigDecimal;
import java.util.UUID;

public interface InventoryService {

    // Must run inside the caller's transaction so the ledger entry commits or rolls back with the stock change.
    void record(
            UUID lotId,
            InventoryLotType lotType,
            InventoryTransactionType transactionType,
            BigDecimal quantityKg,
            String referenceType,
            UUID referenceId
    );
}
