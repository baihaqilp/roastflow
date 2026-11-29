package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
class CherryLotServiceIntegrationTest {

    @Autowired
    private CherryLotService cherryLotService;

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
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldRecordInventoryInEntryWhenCherryLotIsCreated() {

        Purchase purchase = createPurchase(new BigDecimal("25.000"));

        CherryLotResponse lot = cherryLotService.create(
                new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("25.000"))
        );

        List<InventoryTransaction> ledger = inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(lot.id());

        assertThat(ledger).hasSize(1);
        InventoryTransaction entry = ledger.getFirst();
        assertThat(entry.getLotType()).isEqualTo(InventoryLotType.CHERRY);
        assertThat(entry.getTransactionType()).isEqualTo(InventoryTransactionType.IN);
        assertThat(entry.getQuantityKg()).isEqualByComparingTo("25.000");
        assertThat(entry.getReferenceType()).isEqualTo("PURCHASE");
        assertThat(entry.getReferenceId()).isEqualTo(purchase.getId());
    }

    @Test
    void shouldRollBackCherryLotAndLedgerEntryTogether() {

        Purchase purchase = createPurchase(new BigDecimal("25.000"));
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        // Rolling back the caller's transaction must also discard the ledger entry written inside it.
        UUID lotId = transaction.execute(status -> {
            CherryLotResponse lot = cherryLotService.create(
                    new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("10.000"))
            );
            status.setRollbackOnly();
            return lot.id();
        });

        assertThat(cherryLotRepository.findById(lotId)).isEmpty();
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(lotId)).isEmpty();
    }

    @Test
    void shouldRejectLotThatExceedsUnallocatedPurchaseWeight() {

        Purchase purchase = createPurchase(new BigDecimal("25.000"));
        cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("20.000")));

        assertThatThrownBy(() -> cherryLotService.create(
                new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("10.000"))
        ))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Lot weight 10 kg exceeds unallocated purchase weight 5 kg");

        assertThat(cherryLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId())).isEqualByComparingTo("20.000");
        assertThat(inventoryTransactionRepository.findByReferenceId(purchase.getId())).hasSize(1);
    }

    @Test
    void shouldAcceptLotThatExactlyUsesRemainingPurchaseWeight() {

        Purchase purchase = createPurchase(new BigDecimal("25.000"));
        cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("20.000")));
        cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("5.000")));

        assertThat(cherryLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId())).isEqualByComparingTo("25.000");
        assertThat(inventoryTransactionRepository.findByReferenceId(purchase.getId())).hasSize(2);
    }

    @Test
    void shouldAllowOnlyOneOfTwoConcurrentLotsThatTogetherExceedPurchaseWeight() throws Exception {

        Purchase purchase = createPurchase(new BigDecimal("10.000"));
        CountDownLatch start = new CountDownLatch(1);
        Callable<CherryLotResponse> createSixKgLot = () -> {
            start.await();
            return cherryLotService.create(
                    new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("6.000"))
            );
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<CherryLotResponse> first = executor.submit(createSixKgLot);
            Future<CherryLotResponse> second = executor.submit(createSixKgLot);
            start.countDown();

            int succeeded = 0;
            int rejected = 0;
            for (Future<CherryLotResponse> result : List.of(first, second)) {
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

        assertThat(cherryLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId())).isEqualByComparingTo("6.000");
        assertThat(inventoryTransactionRepository.findByReferenceId(purchase.getId())).hasSize(1);
    }

    @Test
    void shouldFailFastWhenPurchaseIsLockedByAnotherTransaction() throws Exception {

        Purchase purchase = createPurchase(new BigDecimal("10.000"));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> holder = executor.submit(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                purchaseRepository.findByIdForUpdate(purchase.getId()).orElseThrow();
                locked.countDown();
                awaitQuietly(release);
            }));
            locked.await(10, TimeUnit.SECONDS);

            long startedAt = System.nanoTime();
            assertThatThrownBy(() -> cherryLotService.create(
                    new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("1.000"))
            )).isInstanceOf(PessimisticLockingFailureException.class);
            long waitedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

            assertThat(waitedMs).isBetween(2_500L, 10_000L);

            release.countDown();
            holder.get(10, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }

        assertThat(cherryLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId())).isEqualByComparingTo("0");
    }

    // Null in "(:status is null or ...)" must bind on PostgreSQL; the depleted lot is drained through the real contract.
    @Test
    void shouldFilterLotsByStatus() {

        Purchase purchase = createPurchase(new BigDecimal("20.000"));
        CherryLotResponse available = cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("10.000")));
        CherryLotResponse depleted = cherryLotService.create(new CreateCherryLotRequest(purchase.getId(), uniqueCode("CH"), new BigDecimal("10.000")));
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                cherryLotService.consumeForProcessing(depleted.id(), new BigDecimal("10.000"), LocalDate.of(2026, 10, 6)));
        PageQuery page = new PageQuery(0, 100);

        assertThat(cherryLotService.findAll(page, CherryLotStatus.AVAILABLE).content()).extracting(CherryLotResponse::id)
                .contains(available.id()).doesNotContain(depleted.id());
        assertThat(cherryLotService.findAll(page, CherryLotStatus.DEPLETED).content()).extracting(CherryLotResponse::id)
                .contains(depleted.id()).doesNotContain(available.id());
        assertThat(cherryLotService.findAll(page, null).content()).extracting(CherryLotResponse::id)
                .contains(available.id(), depleted.id());
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Purchase createPurchase(BigDecimal totalWeightKg) {

        String suffix = UUID.randomUUID().toString();
        Supplier supplier = supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara"));
        Farm farm = farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara"));
        CoffeeVariety variety = coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix));

        return purchaseRepository.save(new Purchase(
                supplier,
                farm,
                variety,
                LocalDate.of(2026, 10, 5),
                new BigDecimal("30000"),
                totalWeightKg
        ));
    }

    private String uniqueCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
