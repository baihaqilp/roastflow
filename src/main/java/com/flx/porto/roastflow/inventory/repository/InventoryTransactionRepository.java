package com.flx.porto.roastflow.inventory.repository;

import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryTransactionRepository
        extends JpaRepository<InventoryTransaction, UUID> {

    List<InventoryTransaction> findByLotIdOrderByCreatedAtAsc(UUID lotId);

    List<InventoryTransaction> findByReferenceId(UUID referenceId);
}