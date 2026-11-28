package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.dto.LotMismatch;
import com.flx.porto.roastflow.inventory.model.dto.ReconciliationResponse;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// The shared container holds rows from other tests, so assertions look only at the lots created here.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class InventoryReconciliationIntegrationTest {

    @Autowired private InventoryReconciliationService reconciliationService;
    @Autowired private InventoryService inventoryService;
    @Autowired private CherryLotService cherryLotService;
    @Autowired private CherryLotRepository cherryLotRepository;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private CoffeeVarietyRepository coffeeVarietyRepository;
    @Autowired private PurchaseRepository purchaseRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void shouldNotReportLotWhoseLedgerMatchesStock() {

        CherryLotResponse lot = cherryLotService.create(
                new CreateCherryLotRequest(purchase().getId(), code(), new BigDecimal("12.000")));

        assertThat(mismatchFor(reconciliationService.reconcile(), lot.id())).isEmpty();
    }

    @Test
    void shouldReportStockThatNeverReachedTheLedger() {

        // Same shape as the dev lot created before H1: saved without its IN entry.
        CherryLot lot = cherryLotRepository.save(new CherryLot(purchase(), code(), new BigDecimal("10.000")));

        LotMismatch mismatch = mismatchFor(reconciliationService.reconcile(), lot.getId()).orElseThrow();

        assertThat(mismatch.lotType()).isEqualTo(InventoryLotType.CHERRY);
        assertThat(mismatch.lotCode()).isEqualTo(lot.getLotCode());
        assertThat(mismatch.stockRemainingKg()).isEqualByComparingTo("10.000");
        assertThat(mismatch.ledgerBalanceKg()).isEqualByComparingTo("0");
        assertThat(mismatch.differenceKg()).isEqualByComparingTo("10.000");
    }

    @Test
    void shouldReportLedgerEntriesForLotsThatDoNotExist() {

        UUID orphanLotId = UUID.randomUUID();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> inventoryService.record(
                orphanLotId, InventoryLotType.GREEN_BEAN, InventoryTransactionType.IN, new BigDecimal("2.500"),
                "TEST", UUID.randomUUID()));

        LotMismatch mismatch = mismatchFor(reconciliationService.reconcile(), orphanLotId).orElseThrow();

        assertThat(mismatch.stockRemainingKg()).isNull();
        assertThat(mismatch.ledgerBalanceKg()).isEqualByComparingTo("2.500");
    }

    @Test
    void shouldCountInAndOutWhenComputingTheLedgerBalance() {

        CherryLotResponse lot = cherryLotService.create(
                new CreateCherryLotRequest(purchase().getId(), code(), new BigDecimal("12.000")));
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> inventoryService.record(
                lot.id(), InventoryLotType.CHERRY, InventoryTransactionType.OUT_PROCESSING, new BigDecimal("5.000"),
                "TEST", UUID.randomUUID()));

        LotMismatch mismatch = mismatchFor(reconciliationService.reconcile(), lot.id()).orElseThrow();

        // Ledger says 7 kg left but the lot was never decreased: exactly the drift reconciliation must surface.
        assertThat(mismatch.ledgerBalanceKg()).isEqualByComparingTo("7.000");
        assertThat(mismatch.stockRemainingKg()).isEqualByComparingTo("12.000");
    }

    @Test
    void shouldGiveEveryTransactionTypeTheDirectionItsEnumDeclares() {

        Map<InventoryTransactionType, UUID> lotByType = new EnumMap<>(InventoryTransactionType.class);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (InventoryTransactionType type : InventoryTransactionType.values()) {
                UUID lotId = UUID.randomUUID();
                lotByType.put(type, lotId);
                inventoryService.record(lotId, InventoryLotType.GREEN_BEAN, type, new BigDecimal("1.000"), "TEST", UUID.randomUUID());
            }
        });

        ReconciliationResponse response = reconciliationService.reconcile();

        // Each lot has a single entry and no owner, so its balance is +1 for inbound types and -1 otherwise.
        lotByType.forEach((type, lotId) -> assertThat(mismatchFor(response, lotId).orElseThrow().ledgerBalanceKg())
                .as(type.name())
                .isEqualByComparingTo(type.isInbound() ? "1.000" : "-1.000"));
    }

    private static Optional<LotMismatch> mismatchFor(ReconciliationResponse response, UUID lotId) {
        return response.mismatches().stream().filter(m -> m.lotId().equals(lotId)).findFirst();
    }

    private Purchase purchase() {
        String suffix = UUID.randomUUID().toString();
        return purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara")),
                farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                LocalDate.of(2026, 10, 1),
                new BigDecimal("30000"),
                new BigDecimal("50.000")
        ));
    }

    private static String code() {
        return "CH-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
