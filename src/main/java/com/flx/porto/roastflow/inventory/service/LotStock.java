package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;

import java.math.BigDecimal;
import java.util.UUID;

public record LotStock(UUID lotId, InventoryLotType lotType, String lotCode, BigDecimal remainingWeightKg) {
}
