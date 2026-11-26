package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class InventoryServiceIntegrationTest {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;

    @Test
    void shouldRejectLedgerEntryOutsideCallerTransaction() {

        UUID referenceId = UUID.randomUUID();

        assertThatThrownBy(() -> inventoryService.record(
                UUID.randomUUID(),
                InventoryLotType.CHERRY,
                InventoryTransactionType.OUT_PROCESSING,
                new BigDecimal("1.000"),
                "PROCESSING_BATCH",
                referenceId
        ))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(inventoryTransactionRepository.findByReferenceId(referenceId)).isEmpty();
    }
}
