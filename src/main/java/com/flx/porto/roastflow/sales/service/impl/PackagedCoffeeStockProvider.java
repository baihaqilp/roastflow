package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.service.LotStock;
import com.flx.porto.roastflow.inventory.service.LotStockProvider;
import com.flx.porto.roastflow.sales.repository.PackagingRunRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Stock in pieces becomes kg through the fixed net weight, so reconciliation compares it with the ledger like any lot.
@Component
public class PackagedCoffeeStockProvider implements LotStockProvider {

    private final PackagingRunRepository packagingRunRepository;

    public PackagedCoffeeStockProvider(PackagingRunRepository packagingRunRepository) {
        this.packagingRunRepository = packagingRunRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LotStock> currentStock() {
        return packagingRunRepository.findAllWithProduct().stream()
                .map(run -> new LotStock(run.getId(), InventoryLotType.PACKAGED_COFFEE, run.getCode(), run.getRemainingWeightKg()))
                .toList();
    }
}
