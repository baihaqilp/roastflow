package com.flx.porto.roastflow;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import com.flx.porto.roastflow.procurement.service.CoffeeVarietyService;
import com.flx.porto.roastflow.procurement.service.FarmService;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import com.flx.porto.roastflow.procurement.service.SupplierService;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastingTraceabilityResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Drives the whole business flow through the public service contracts, as the REST layer would.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EndToEndWorkflowIntegrationTest {

    @Autowired private SupplierService supplierService;
    @Autowired private FarmService farmService;
    @Autowired private CoffeeVarietyService coffeeVarietyService;
    @Autowired private PurchaseService purchaseService;
    @Autowired private CherryLotService cherryLotService;
    @Autowired private ProcessingBatchService processingBatchService;
    @Autowired private GreenBeanLotService greenBeanLotService;
    @Autowired private RoastingBatchService roastingBatchService;
    @Autowired private InventoryTransactionRepository inventoryTransactionRepository;

    @Test
    void shouldTraceCherryPurchaseThroughRoastingWithLedgerMatchingStock() {

        String run = UUID.randomUUID().toString().substring(0, 8);
        PurchaseResponse purchase = purchaseService.create(new CreatePurchaseRequest(
                supplierService.create(new CreateSupplierRequest("Pak Budi " + run, "081234567890", "Banjarnegara")).id(),
                farmService.create(new CreateFarmRequest("Kebun Budi " + run, "Banjarnegara")).id(),
                coffeeVarietyService.create(new CreateCoffeeVarietyRequest("Sigarar Utang " + run)).id(),
                LocalDate.of(2026, 9, 1),
                new BigDecimal("35000"),
                new BigDecimal("25.000")
        ));
        CherryLotResponse cherryLot = cherryLotService.create(
                new CreateCherryLotRequest(purchase.id(), "CH-E2E-" + run, new BigDecimal("25.000")));

        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.id(), "PB-E2E-" + run, ProcessingMethod.NATURAL, new BigDecimal("25.000"), LocalDate.of(2026, 9, 1))).id();
        processingBatchService.startProcessing(batchId);
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SORTING, LocalDate.of(2026, 9, 1), null, new BigDecimal("23.500"), "Floaters removed"));
        processingBatchService.startDrying(batchId, LocalDate.of(2026, 9, 2));
        processingBatchService.complete(batchId, new CompleteProcessingBatchRequest(
                new BigDecimal("5.000"), LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27), "GB-E2E-" + run));

        GreenBeanLotResponse greenBean = greenBeanLotService.findAll().stream()
                .filter(lot -> batchId.equals(lot.processingBatchId())).findFirst().orElseThrow();
        GreenBeanSortingResponse sorting = greenBeanLotService.sort(greenBean.id(), new SortGreenBeanLotRequest(
                LocalDate.of(2026, 10, 12), new BigDecimal("5.000"), new BigDecimal("4.200"), new BigDecimal("0.600"),
                "GB-E2E-G-" + run, "GB-E2E-D-" + run, null));
        RoastingBatchResponse roast = roastingBatchService.create(new CreateRoastingBatchRequest(
                "RB-E2E-" + run, sorting.goodLotId(), LocalDate.of(2026, 10, 14),
                new BigDecimal("1.250"), new BigDecimal("1.010"), RoastLevel.MEDIUM, "Drop at 205 C"));

        assertThat(roast.greenBeanLotId()).isEqualTo(sorting.goodLotId());
        assertThat(sorting.sourceLotId()).isEqualTo(greenBean.id());
        assertThat(sorting.unaccountedWeightKg()).isEqualByComparingTo("0.200");

        RoastingTraceabilityResponse trace = roastingBatchService.trace(roast.id());
        assertThat(trace.greenBean().lineage()).extracting(GreenBeanTraceResponse.TracedLot::lotId)
                .containsExactly(sorting.goodLotId(), greenBean.id());
        assertThat(trace.greenBean().origin().sourceType()).isEqualTo("PROCESSING_BATCH");
        assertThat(trace.greenBean().origin().processingBatch().id()).isEqualTo(batchId);
        assertThat(trace.greenBean().origin().processingBatch().steps()).singleElement()
                .satisfies(step -> assertThat(step.weightKg()).isEqualByComparingTo("23.500"));
        assertThat(trace.greenBean().origin().cherryLot().id()).isEqualTo(cherryLot.id());
        assertThat(trace.greenBean().origin().purchase().id()).isEqualTo(purchase.id());
        assertThat(trace.greenBean().origin().purchase().supplierName()).isEqualTo("Pak Budi " + run);

        assertLedgerMatches(cherryLot.id(), cherryLotService.findById(cherryLot.id()).remainingWeightKg(), "0");
        assertLedgerMatches(greenBean.id(), greenBeanLotService.findById(greenBean.id()).remainingWeightKg(), "0");
        assertLedgerMatches(sorting.goodLotId(), greenBeanLotService.findById(sorting.goodLotId()).remainingWeightKg(), "2.950");
        assertLedgerMatches(sorting.defectLotId(), greenBeanLotService.findById(sorting.defectLotId()).remainingWeightKg(), "0.600");
        assertLedgerMatches(roast.roastedCoffeeLotId(), roast.roastedRemainingWeightKg(), "1.010");
    }

    private void assertLedgerMatches(UUID lotId, BigDecimal remainingWeightKg, String expectedKg) {
        BigDecimal ledgerBalance = inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(lotId).stream()
                .map(entry -> entry.getTransactionType() == InventoryTransactionType.IN
                        ? entry.getQuantityKg() : entry.getQuantityKg().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(ledgerBalance).as("ledger balance of lot %s", lotId).isEqualByComparingTo(remainingWeightKg);
        assertThat(remainingWeightKg).isEqualByComparingTo(expectedKg);
    }
}
