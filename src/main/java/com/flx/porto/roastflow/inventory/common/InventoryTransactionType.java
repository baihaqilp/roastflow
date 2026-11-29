package com.flx.porto.roastflow.inventory.common;

// Names are stored in inventory_transactions: add new ones, never rename. Quantities are always positive; the type gives the direction.
public enum InventoryTransactionType {
    IN(true),
    OUT_PROCESSING(false),
    OUT_ROASTING(false),
    OUT_SORTING(false),
    OUT_DISPOSAL(false),
    ADJUSTMENT_IN(true),
    ADJUSTMENT_OUT(false),
    OUT_PACKAGING(false),
    OUT_SALE(false);

    private final boolean inbound;

    InventoryTransactionType(boolean inbound) {
        this.inbound = inbound;
    }

    public boolean isInbound() {
        return inbound;
    }
}
