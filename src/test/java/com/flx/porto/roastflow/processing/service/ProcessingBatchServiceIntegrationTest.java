package com.flx.porto.roastflow.processing.service;

import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.model.dto.ProcessingStepResponse;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.processing.repository.ProcessingStepRepository;
import com.flx.porto.roastflow.processing.service.impl.ProcessingBatchServiceImpl;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import com.flx.porto.roastflow.processing.model.dto.CancelProcessingBatchRequest;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ProcessingBatchServiceIntegrationTest {

    @Autowired
    private ProcessingBatchService processingBatchService;

    @Autowired
    private ProcessingBatchRepository processingBatchRepository;

    @Autowired
    private ProcessingStepRepository processingStepRepository;

    @Autowired
    private CherryLotRepository cherryLotRepository;

    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private CoffeeVarietyRepository coffeeVarietyRepository;

    @Autowired
    private PurchaseRepository purchaseRepository;

    @Autowired
    private GreenBeanLotRepository greenBeanLotRepository;

    @BeforeEach
    void cleanDatabase() {
        greenBeanLotRepository.deleteAll();
        inventoryTransactionRepository.deleteAll();
        processingStepRepository.deleteAll();
        processingBatchRepository.deleteAll();
        cherryLotRepository.deleteAll();
        purchaseRepository.deleteAll();
        supplierRepository.deleteAll();
        farmRepository.deleteAll();
        coffeeVarietyRepository.deleteAll();
    }

    @Test
    void shouldCreateProcessingBatchAndUpdateCherryLotAndInventoryAtomically() {

        CherryLot cherryLot = createCherryLot("CH-ATOMIC-001", new BigDecimal("50.000"));

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        "PB-ATOMIC-001",
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.NATURAL,
                        new BigDecimal("10.000"),
                        LocalDate.of(2026, 10, 5)
                );

        ProcessingBatchResponse response =
                processingBatchService.create(request);

        // ProcessingBatch created
        assertThat(response.id()).isNotNull();
        assertThat(response.batchCode()).isEqualTo("PB-ATOMIC-001");
        assertThat(response.inputWeightKg())
                .isEqualByComparingTo("10.000");

        // CherryLot decreased
        CherryLot updatedCherryLot =
                cherryLotRepository.findById(cherryLot.getId())
                        .orElseThrow();

        assertThat(updatedCherryLot.getRemainingWeightKg())
                .isEqualByComparingTo("40.000");

        // Inventory transaction created
        List<InventoryTransaction> transactions =
                inventoryTransactionRepository.findByReferenceId(response.id());

        assertThat(transactions).hasSize(1);

        InventoryTransaction transaction = transactions.getFirst();

        assertThat(transaction.getLotId())
                .isEqualTo(cherryLot.getId());

        assertThat(transaction.getLotType())
                .isEqualTo(InventoryLotType.CHERRY);

        assertThat(transaction.getTransactionType())
                .isEqualTo(InventoryTransactionType.OUT_PROCESSING);

        assertThat(transaction.getQuantityKg())
                .isEqualByComparingTo("10.000");

        assertThat(transaction.getReferenceType())
                .isEqualTo("PROCESSING_BATCH");

        assertThat(transaction.getReferenceId())
                .isEqualTo(response.id());
    }

    @Test
    void shouldNotCreateProcessingBatchWhenInputWeightExceedsRemainingCherryLot() {

        CherryLot cherryLot = createCherryLot(
                "CH-ATOMIC-002",
                new BigDecimal("10.000")
        );

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        "PB-ATOMIC-002",
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.NATURAL,
                        new BigDecimal("15.000"),
                        LocalDate.of(2026, 10, 5)
                );

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> processingBatchService.create(request)
                )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Input weight exceeds remaining cherry lot weight");

        // CherryLot must remain unchanged
        CherryLot unchangedCherryLot =
                cherryLotRepository.findById(cherryLot.getId())
                        .orElseThrow();

        assertThat(unchangedCherryLot.getRemainingWeightKg())
                .isEqualByComparingTo("10.000");

        // No ProcessingBatch created
        assertThat(
                processingBatchRepository
                        .findAll()
                        .stream()
                        .filter(batch -> "PB-ATOMIC-002".equals(batch.getBatchCode()))
                        .toList()
        ).isEmpty();

        // No inventory transaction created
        assertThat(
                inventoryTransactionRepository.findAll()
        ).isEmpty();
    }

    @Test
    void shouldAllowOnlyOneOfTwoConcurrentBatchesThatTogetherExceedCherryLot() throws Exception {

        CherryLot cherryLot = createCherryLot("CH-RACE-001", new BigDecimal("10.000"));
        CountDownLatch start = new CountDownLatch(1);
        Callable<ProcessingBatchResponse> consumeSixKg = () -> {
            start.await();
            return processingBatchService.create(new CreateProcessingBatchRequest(
                    cherryLot.getId(),
                    "PB-RACE-" + UUID.randomUUID().toString().substring(0, 8),
                    ProcessingMethod.NATURAL,
                    new BigDecimal("6.000"),
                    LocalDate.of(2026, 10, 5)
            ));
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<ProcessingBatchResponse> first = executor.submit(consumeSixKg);
            Future<ProcessingBatchResponse> second = executor.submit(consumeSixKg);
            start.countDown();

            int succeeded = 0;
            int rejected = 0;
            for (Future<ProcessingBatchResponse> result : List.of(first, second)) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                    succeeded++;
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(BusinessRuleViolationException.class);
                    rejected++;
                }
            }

            assertThat(succeeded).isEqualTo(1);
            assertThat(rejected).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }

        assertThat(cherryLotRepository.findById(cherryLot.getId()).orElseThrow().getRemainingWeightKg())
                .isEqualByComparingTo("4.000");
        assertThat(processingBatchRepository.count()).isEqualTo(1);
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(cherryLot.getId())).hasSize(1);
    }

    @Test
    void shouldRejectBatchThatStartsBeforeCherryPurchaseDate() {

        CherryLot cherryLot = createCherryLot("CH-EARLY-001", new BigDecimal("20.000"));

        assertThatThrownBy(() -> processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.getId(),
                "PB-EARLY-001",
                ProcessingMethod.NATURAL,
                new BigDecimal("5.000"),
                LocalDate.of(2026, 10, 4)
        )))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Processing cannot start before the cherry purchase date");

        assertThat(cherryLotRepository.findById(cherryLot.getId()).orElseThrow().getRemainingWeightKg())
                .isEqualByComparingTo("20.000");
        assertThat(processingBatchRepository.count()).isZero();
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(cherryLot.getId())).isEmpty();
    }

    @Test
    void shouldRunWashedBatchThroughAllStepsToGreenBeanLot() {

        CherryLot cherryLot = createCherryLot("CH-WASHED-001", new BigDecimal("40.000"));
        LocalDate start = LocalDate.of(2026, 10, 5);
        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.getId(), "PB-WASHED-001", ProcessingMethod.WASHED, new BigDecimal("40.000"), start)).id();
        processingBatchService.startProcessing(batchId);

        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.DEPULPING, start, null, new BigDecimal("24.000"), null));
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SORTING, start, null, new BigDecimal("22.500"), "Floaters removed"));
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.WASHING, start.plusDays(1), null, null, null));
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SOAKING, start.plusDays(1), start.plusDays(2), null, "24 h soak"));
        processingBatchService.startDrying(batchId, start.plusDays(2));
        processingBatchService.complete(batchId, new CompleteProcessingBatchRequest(
                new BigDecimal("6.000"), start.plusDays(25), start.plusDays(27), "GB-WASHED-001"));

        List<ProcessingStepResponse> steps = processingBatchService.findSteps(batchId);
        assertThat(steps).extracting(ProcessingStepResponse::stepType).containsExactly(
                ProcessingStepType.DEPULPING, ProcessingStepType.SORTING, ProcessingStepType.WASHING, ProcessingStepType.SOAKING);
        assertThat(steps).extracting(ProcessingStepResponse::sequenceNo).containsExactly(1, 2, 3, 4);
        assertThat(steps.get(1).weightKg()).isEqualByComparingTo("22.500");
        assertThat(greenBeanLotRepository.findAll()).singleElement()
                .satisfies(lot -> assertThat(lot.getProcessingMethod()).isEqualTo(ProcessingMethod.WASHED));
    }

    @Test
    void shouldNotStartDryingBeforeRequiredStepsAreRecorded() {

        CherryLot cherryLot = createCherryLot("CH-NOSTEP-001", new BigDecimal("20.000"));
        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.getId(), "PB-NOSTEP-001", ProcessingMethod.HONEY, new BigDecimal("10.000"),
                LocalDate.of(2026, 10, 5))).id();
        processingBatchService.startProcessing(batchId);

        assertThatThrownBy(() -> processingBatchService.startDrying(batchId, LocalDate.of(2026, 10, 6)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("DEPULPING must be recorded before drying");

        assertThat(processingBatchRepository.findById(batchId).orElseThrow().getStatus())
                .isEqualTo(ProcessingStatus.PROCESSING);
    }

    @Test
    void shouldReturnCherryToLotWhenPlannedBatchIsCanceled() {

        CherryLot cherryLot = createCherryLot("CH-CANCEL-001", new BigDecimal("20.000"));
        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.getId(), "PB-CANCEL-001", ProcessingMethod.NATURAL, new BigDecimal("20.000"),
                LocalDate.of(2026, 10, 6))).id();

        ProcessingBatchResponse canceled = processingBatchService.cancel(batchId,
                new CancelProcessingBatchRequest(LocalDate.of(2026, 10, 5), "Cherry rejected at delivery"));

        assertThat(canceled.status()).isEqualTo(ProcessingStatus.CANCELED);
        assertThat(canceled.cancellationReason()).isEqualTo("Cherry rejected at delivery");
        CherryLot restored = cherryLotRepository.findById(cherryLot.getId()).orElseThrow();
        assertThat(restored.getRemainingWeightKg()).isEqualByComparingTo("20.000");
        assertThat(restored.getStatus()).isEqualTo(CherryLotStatus.AVAILABLE);
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(cherryLot.getId()))
                .extracting(InventoryTransaction::getTransactionType, InventoryTransaction::getReferenceType)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(InventoryTransactionType.OUT_PROCESSING, "PROCESSING_BATCH"),
                        org.assertj.core.groups.Tuple.tuple(InventoryTransactionType.IN, "PROCESSING_BATCH_CANCELLATION"));
    }

    @Test
    void shouldKeepCherryConsumedWhenBatchIsCanceledDuringProcessing() {

        CherryLot cherryLot = createCherryLot("CH-CANCEL-002", new BigDecimal("20.000"));
        UUID batchId = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLot.getId(), "PB-CANCEL-002", ProcessingMethod.NATURAL, new BigDecimal("12.000"),
                LocalDate.of(2026, 10, 6))).id();
        processingBatchService.startProcessing(batchId);

        processingBatchService.cancel(batchId,
                new CancelProcessingBatchRequest(LocalDate.of(2026, 10, 7), "Mould"));

        assertThat(cherryLotRepository.findById(cherryLot.getId()).orElseThrow().getRemainingWeightKg())
                .isEqualByComparingTo("8.000");
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(cherryLot.getId())).hasSize(1);
    }

    @Test
    void shouldNotCreateDuplicateProcessingBatch() {

        CherryLot cherryLot = createCherryLot(
                "CH-ATOMIC-003",
                new BigDecimal("50.000")
        );

        CreateProcessingBatchRequest firstRequest =
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        "PB-ATOMIC-003",
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.HONEY,
                        new BigDecimal("10.000"),
                        LocalDate.of(2026, 10, 5)
                );

        processingBatchService.create(firstRequest);

        CreateProcessingBatchRequest duplicateRequest =
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        "PB-ATOMIC-003",
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.HONEY,
                        new BigDecimal("5.000"),
                        LocalDate.of(2026, 10, 5)
                );

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> processingBatchService.create(duplicateRequest)
                )
                .isInstanceOf(
                        com.flx.porto.roastflow.common.exception.DuplicateResourceException.class
                );

        // Only first batch exists
        assertThat(processingBatchRepository.findAll())
                .hasSize(1);

        // CherryLot decreased only once
        CherryLot updatedCherryLot =
                cherryLotRepository.findById(cherryLot.getId())
                        .orElseThrow();

        assertThat(updatedCherryLot.getRemainingWeightKg())
                .isEqualByComparingTo("40.000");

        // Only one inventory transaction
        assertThat(inventoryTransactionRepository.findAll())
                .hasSize(1);
    }

    @Test
    void shouldCompleteBatchAndCreateGreenBeanLotAndInventoryAtomically() {

        UUID batchId = createDryingBatch("CH-ATOMIC-004", "PB-ATOMIC-004");
        LocalDate dryingEnd = LocalDate.now();

        processingBatchService.complete(
                batchId,
                new CompleteProcessingBatchRequest(
                        new BigDecimal("2.500"),
                        dryingEnd,
                        dryingEnd.plusDays(2),
                        "GB-ATOMIC-004"
                )
        );

        ProcessingBatch completedBatch =
                processingBatchRepository.findById(batchId).orElseThrow();

        assertThat(completedBatch.getStatus()).isEqualTo(ProcessingStatus.COMPLETED);

        List<GreenBeanLot> lots = greenBeanLotRepository.findAll();
        assertThat(lots).hasSize(1);

        GreenBeanLot lot = lots.getFirst();
        assertThat(lot.getLotCode()).isEqualTo("GB-ATOMIC-004");
        assertThat(lot.getProcessingBatch().getId()).isEqualTo(batchId);
        assertThat(lot.getInitialWeightKg()).isEqualByComparingTo("2.500");
        assertThat(lot.getHullingDate()).isEqualTo(dryingEnd.plusDays(2));

        List<InventoryTransaction> greenBeanTransactions =
                inventoryTransactionRepository.findByReferenceId(batchId)
                        .stream()
                        .filter(t -> t.getLotType() == InventoryLotType.GREEN_BEAN)
                        .toList();

        assertThat(greenBeanTransactions).hasSize(1);

        InventoryTransaction transaction = greenBeanTransactions.getFirst();
        assertThat(transaction.getLotId()).isEqualTo(lot.getId());
        assertThat(transaction.getTransactionType()).isEqualTo(InventoryTransactionType.IN);
        assertThat(transaction.getQuantityKg()).isEqualByComparingTo("2.500");
        assertThat(transaction.getReferenceType()).isEqualTo("PROCESSING_BATCH");
    }

    @Test
    void shouldRollBackBatchCompletionWhenGreenBeanLotIsRejected() {

        UUID batchId = createDryingBatch("CH-ATOMIC-005", "PB-ATOMIC-005");
        LocalDate dryingEnd = LocalDate.now();

        // batch.complete() succeeds in memory first; the lot then rejects the hulling date.
        CompleteProcessingBatchRequest request =
                new CompleteProcessingBatchRequest(
                        new BigDecimal("2.500"),
                        dryingEnd,
                        dryingEnd.minusDays(1),
                        "GB-ATOMIC-005"
                );

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> processingBatchService.complete(batchId, request)
                )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hulling date cannot be before drying end date");

        ProcessingBatch unchangedBatch =
                processingBatchRepository.findById(batchId).orElseThrow();

        assertThat(unchangedBatch.getStatus()).isEqualTo(ProcessingStatus.DRYING);
        assertThat(unchangedBatch.getOutputGreenBeanKg()).isNull();
        assertThat(unchangedBatch.getDryingEndDate()).isNull();

        assertThat(greenBeanLotRepository.findAll()).isEmpty();

        assertThat(inventoryTransactionRepository.findAll())
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.OUT_PROCESSING);
    }

    @Test
    void shouldRollBackBatchCompletionWhenGreenBeanLotCodeAlreadyExists() {

        CherryLot cherryLot = createCherryLot("CH-ATOMIC-006", new BigDecimal("20.000"));
        UUID firstBatchId = startDryingBatch(cherryLot, "PB-ATOMIC-006A");
        UUID secondBatchId = startDryingBatch(cherryLot, "PB-ATOMIC-006B");
        LocalDate dryingEnd = LocalDate.now();

        processingBatchService.complete(
                firstBatchId,
                new CompleteProcessingBatchRequest(
                        new BigDecimal("2.500"), dryingEnd, dryingEnd, "GB-ATOMIC-006"
                )
        );

        CompleteProcessingBatchRequest duplicateLotCode =
                new CompleteProcessingBatchRequest(
                        new BigDecimal("3.000"), dryingEnd, dryingEnd, "gb-atomic-006"
                );

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> processingBatchService.complete(secondBatchId, duplicateLotCode)
                )
                .isInstanceOf(com.flx.porto.roastflow.common.exception.DuplicateResourceException.class)
                .hasMessage("Green bean lot already exists: gb-atomic-006");

        ProcessingBatch unchangedBatch =
                processingBatchRepository.findById(secondBatchId).orElseThrow();

        assertThat(unchangedBatch.getStatus()).isEqualTo(ProcessingStatus.DRYING);
        assertThat(unchangedBatch.getOutputGreenBeanKg()).isNull();

        assertThat(greenBeanLotRepository.findAll())
                .extracting(GreenBeanLot::getLotCode)
                .containsExactly("GB-ATOMIC-006");

        assertThat(inventoryTransactionRepository.findByReferenceId(secondBatchId))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.OUT_PROCESSING);
    }

    private UUID startDryingBatch(CherryLot cherryLot, String batchCode) {

        UUID batchId = processingBatchService.create(
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        batchCode,
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.NATURAL,
                        new BigDecimal("10.000"),
                        LocalDate.now().minusDays(20)
                )
        ).id();

        processingBatchService.startProcessing(batchId);
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SORTING, LocalDate.now().minusDays(20), null, null, null));
        processingBatchService.startDrying(batchId, LocalDate.now().minusDays(10));

        return batchId;
    }

    private UUID createDryingBatch(String cherryLotCode, String batchCode) {

        CherryLot cherryLot = createCherryLot(cherryLotCode, new BigDecimal("20.000"));

        UUID batchId = processingBatchService.create(
                new CreateProcessingBatchRequest(
                        cherryLot.getId(),
                        batchCode,
                        com.flx.porto.roastflow.processing.common.ProcessingMethod.NATURAL,
                        new BigDecimal("10.000"),
                        LocalDate.now().minusDays(20)
                )
        ).id();

        processingBatchService.startProcessing(batchId);
        processingBatchService.recordStep(batchId, new RecordProcessingStepRequest(
                ProcessingStepType.SORTING, LocalDate.now().minusDays(20), null, null, null));
        processingBatchService.startDrying(batchId, LocalDate.now().minusDays(10));

        return batchId;
    }

    private CherryLot createCherryLot(
            String lotCode,
            BigDecimal weight
    ) {

        Supplier supplier =
                supplierRepository.save(
                        new Supplier(
                                "Supplier " + lotCode,
                                "081234567890",
                                "Banjarnegara"
                        )
                );

        Farm farm =
                farmRepository.save(
                        new Farm(
                                "Farm " + lotCode,
                                "Banjarnegara"
                        )
                );

        CoffeeVariety variety =
                coffeeVarietyRepository.save(
                        new CoffeeVariety("Arabica")
                );

        Purchase purchase =
                purchaseRepository.save(
                        new Purchase(
                                supplier,
                                farm,
                                variety,
                                LocalDate.of(2026, 10, 5),
                                new BigDecimal("30000"),
                                weight
                        )
                );

        CherryLot cherryLot =
                new CherryLot(
                        purchase,
                        lotCode,
                        weight
                );

        return cherryLotRepository.save(cherryLot);
    }
}