package com.flx.porto.roastflow.inventory.repository;

import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface InventoryTransactionRepository
        extends JpaRepository<InventoryTransaction, UUID> {

    List<InventoryTransaction> findByLotIdOrderByCreatedAtAsc(UUID lotId);

    List<InventoryTransaction> findByReferenceId(UUID referenceId);

    // The inbound list must match InventoryTransactionType.isInbound(); a test checks every type against it.
    @Query("""
            select t.lotId as lotId, t.lotType as lotType,
                   sum(case when t.transactionType in (
                                com.flx.porto.roastflow.inventory.common.InventoryTransactionType.IN,
                                com.flx.porto.roastflow.inventory.common.InventoryTransactionType.ADJUSTMENT_IN)
                            then t.quantityKg else -t.quantityKg end) as balanceKg
            from InventoryTransaction t
            group by t.lotId, t.lotType
            """)
    List<LedgerBalance> sumBalancesByLot();
}