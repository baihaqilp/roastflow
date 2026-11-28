package com.flx.porto.roastflow.inventory.common;

public enum InventoryTransactionType {
    IN,
    OUT_PROCESSING,
    OUT_ROASTING,
    ADJUSTMENT,
    // Append only: names are stored in inventory_transactions.
    OUT_SORTING,
    OUT_DISPOSAL
}
