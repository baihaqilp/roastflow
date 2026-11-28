package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.service.LotStock;
import com.flx.porto.roastflow.inventory.service.LotStockProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class GreenBeanLotStockProvider implements LotStockProvider {

    private final GreenBeanLotRepository greenBeanLotRepository;

    public GreenBeanLotStockProvider(GreenBeanLotRepository greenBeanLotRepository) {
        this.greenBeanLotRepository = greenBeanLotRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LotStock> currentStock() {
        return greenBeanLotRepository.findAll().stream()
                .map(lot -> new LotStock(lot.getId(), InventoryLotType.GREEN_BEAN, lot.getLotCode(), lot.getRemainingWeightKg()))
                .toList();
    }
}
