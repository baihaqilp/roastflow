package com.flx.porto.roastflow.inventory.repository;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;

import java.math.BigDecimal;
import java.util.UUID;

public interface LedgerBalance {

    UUID getLotId();

    InventoryLotType getLotType();

    BigDecimal getBalanceKg();
}
