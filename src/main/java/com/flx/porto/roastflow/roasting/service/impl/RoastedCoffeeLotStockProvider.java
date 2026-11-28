package com.flx.porto.roastflow.roasting.service.impl;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.service.LotStock;
import com.flx.porto.roastflow.inventory.service.LotStockProvider;
import com.flx.porto.roastflow.roasting.repository.RoastedCoffeeLotRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class RoastedCoffeeLotStockProvider implements LotStockProvider {

    private final RoastedCoffeeLotRepository roastedCoffeeLotRepository;

    public RoastedCoffeeLotStockProvider(RoastedCoffeeLotRepository roastedCoffeeLotRepository) {
        this.roastedCoffeeLotRepository = roastedCoffeeLotRepository;
    }

    // A roasted lot has no code of its own; the roasting batch code identifies it.
    @Override
    @Transactional(readOnly = true)
    public List<LotStock> currentStock() {
        return roastedCoffeeLotRepository.findAll().stream()
                .map(lot -> new LotStock(lot.getId(), InventoryLotType.ROASTED_COFFEE,
                        lot.getRoastingBatch().getBatchCode(), lot.getRemainingWeightKg()))
                .toList();
    }
}
