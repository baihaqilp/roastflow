package com.flx.porto.roastflow.inventory.service.impl;

import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryTransactionRepository inventoryTransactionRepository;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    @Test
    void shouldSaveLedgerEntryWithAllFields() {

        UUID lotId = UUID.randomUUID();
        UUID referenceId = UUID.randomUUID();

        inventoryService.record(
                lotId,
                InventoryLotType.CHERRY,
                InventoryTransactionType.OUT_PROCESSING,
                new BigDecimal("15.000"),
                "PROCESSING_BATCH",
                referenceId
        );

        ArgumentCaptor<InventoryTransaction> captor =
                ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(inventoryTransactionRepository).save(captor.capture());

        InventoryTransaction transaction = captor.getValue();
        assertThat(transaction.getLotId()).isEqualTo(lotId);
        assertThat(transaction.getLotType()).isEqualTo(InventoryLotType.CHERRY);
        assertThat(transaction.getTransactionType()).isEqualTo(InventoryTransactionType.OUT_PROCESSING);
        assertThat(transaction.getQuantityKg()).isEqualByComparingTo("15.000");
        assertThat(transaction.getReferenceType()).isEqualTo("PROCESSING_BATCH");
        assertThat(transaction.getReferenceId()).isEqualTo(referenceId);
    }
}
