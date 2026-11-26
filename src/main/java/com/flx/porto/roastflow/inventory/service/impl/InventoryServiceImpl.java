package com.flx.porto.roastflow.inventory.service.impl;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class InventoryServiceImpl implements InventoryService {

    private final InventoryTransactionRepository inventoryTransactionRepository;

    public InventoryServiceImpl(InventoryTransactionRepository inventoryTransactionRepository) {
        this.inventoryTransactionRepository = inventoryTransactionRepository;
    }

    @Override
    public void record(
            UUID lotId,
            InventoryLotType lotType,
            InventoryTransactionType transactionType,
            BigDecimal quantityKg,
            String referenceType,
            UUID referenceId
    ) {
        inventoryTransactionRepository.save(
                new InventoryTransaction(
                        lotId,
                        lotType,
                        transactionType,
                        quantityKg,
                        referenceType,
                        referenceId
                )
        );
    }
}
