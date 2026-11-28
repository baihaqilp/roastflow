package com.flx.porto.roastflow.procurement.service.impl;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.service.LotStock;
import com.flx.porto.roastflow.inventory.service.LotStockProvider;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class CherryLotStockProvider implements LotStockProvider {

    private final CherryLotRepository cherryLotRepository;

    public CherryLotStockProvider(CherryLotRepository cherryLotRepository) {
        this.cherryLotRepository = cherryLotRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LotStock> currentStock() {
        return cherryLotRepository.findAll().stream()
                .map(lot -> new LotStock(lot.getId(), InventoryLotType.CHERRY, lot.getLotCode(), lot.getRemainingWeightKg()))
                .toList();
    }
}
