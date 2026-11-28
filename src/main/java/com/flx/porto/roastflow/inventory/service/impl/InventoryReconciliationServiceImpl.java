package com.flx.porto.roastflow.inventory.service.impl;

import com.flx.porto.roastflow.inventory.model.dto.LotMismatch;
import com.flx.porto.roastflow.inventory.model.dto.ReconciliationResponse;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.inventory.repository.LedgerBalance;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import com.flx.porto.roastflow.inventory.service.LotStock;
import com.flx.porto.roastflow.inventory.service.LotStockProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InventoryReconciliationServiceImpl implements InventoryReconciliationService {

    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final List<LotStockProvider> lotStockProviders;

    public InventoryReconciliationServiceImpl(
            InventoryTransactionRepository inventoryTransactionRepository,
            List<LotStockProvider> lotStockProviders
    ) {
        this.inventoryTransactionRepository = inventoryTransactionRepository;
        this.lotStockProviders = lotStockProviders;
    }

    // Reads only; a mismatch is reported for a person to investigate, never corrected automatically.
    @Override
    public ReconciliationResponse reconcile() {

        Map<UUID, LedgerBalance> ledger = new HashMap<>();
        inventoryTransactionRepository.sumBalancesByLot().forEach(balance -> ledger.put(balance.getLotId(), balance));

        List<LotMismatch> mismatches = new ArrayList<>();
        int checkedLots = 0;

        for (LotStockProvider provider : lotStockProviders) {
            for (LotStock stock : provider.currentStock()) {
                checkedLots++;
                LedgerBalance balance = ledger.remove(stock.lotId());
                BigDecimal ledgerKg = balance == null ? BigDecimal.ZERO : balance.getBalanceKg();
                if (ledgerKg.compareTo(stock.remainingWeightKg()) != 0) {
                    mismatches.add(new LotMismatch(stock.lotId(), stock.lotType(), stock.lotCode(),
                            stock.remainingWeightKg(), ledgerKg, stock.remainingWeightKg().subtract(ledgerKg)));
                }
            }
        }

        for (LedgerBalance orphan : ledger.values()) {
            checkedLots++;
            mismatches.add(new LotMismatch(orphan.getLotId(), orphan.getLotType(), null,
                    null, orphan.getBalanceKg(), orphan.getBalanceKg().negate()));
        }

        mismatches.sort(Comparator.comparing(LotMismatch::lotType).thenComparing(m -> String.valueOf(m.lotCode())));
        return new ReconciliationResponse(checkedLots, mismatches.size(), List.copyOf(mismatches));
    }
}
