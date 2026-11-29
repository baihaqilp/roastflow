package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.PackableProductResponse;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateProductRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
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
@Import({TestcontainersConfiguration.class, StockFixtures.class})
class PackagingIntegrationTest {

    private static final LocalDate PACKED = StockFixtures.ROASTED.plusDays(1);

    @Autowired
    private PackagingService packagingService;

    @Autowired
    private ProductService productService;

    @Autowired
    private RoastedCoffeeLotService roastedCoffeeLotService;

    @Autowired
    private InventoryTransactionRepository inventoryTransactionRepository;

    @Autowired
    private InventoryReconciliationService reconciliationService;

    @Autowired
    private StockFixtures stock;

    @Test
    void shouldMoveRoastedCoffeeIntoPackedPiecesWithBalancedLedger() {

        RoastingBatchResponse roast = stock.roasted("3.000", "2.400");
        ProductResponse pouch = product(250);

        PackagingRunResponse run = packagingService.create(request(pouch, roast, 8, "2.080"));

        assertThat(run.code()).matches("PK-" + PACKED.getYear() + "-\\d{4}");
        assertThat(run.roastingBatchCode()).isEqualTo(roast.batchCode());
        assertThat(run.packedWeightKg()).isEqualByComparingTo("2.000");
        assertThat(run.packagingLossKg()).isEqualByComparingTo("0.080");
        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).remainingWeightKg()).isEqualByComparingTo("0.320");
        assertThat(inventoryTransactionRepository.findByReferenceId(run.id()))
                .extracting(InventoryTransaction::getLotType, InventoryTransaction::getTransactionType)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.ROASTED_COFFEE, InventoryTransactionType.OUT_PACKAGING),
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.PACKAGED_COFFEE, InventoryTransactionType.IN));
        assertThat(reconciliationService.reconcile().mismatches())
                .noneMatch(mismatch -> Set.of(run.id(), roast.roastedCoffeeLotId()).contains(mismatch.lotId()));
        assertThat(packagingService.findAll(new PageQuery(0, 100)).content())
                .filteredOn(listed -> listed.id().equals(run.id()))
                .singleElement()
                .satisfies(listed -> assertThat(listed.roastingBatchCode()).isEqualTo(roast.batchCode()));
    }

    @Test
    void shouldLeaveTheRoastedLotUntouchedWhenLessThanTheNetWeightIsUsed() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");

        assertThatThrownBy(() -> packagingService.create(request(product(250), roast, 4, "0.990")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("less than 4 x 250 g");

        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).remainingWeightKg()).isEqualByComparingTo("1.000");
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(roast.roastedCoffeeLotId()))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.IN);
    }

    @Test
    void shouldRefuseMoreThanTheLotHoldsOrADateBeforeTheRoast() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        ProductResponse pouch = product(250);

        assertThatThrownBy(() -> packagingService.create(request(pouch, roast, 5, "1.250")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Not enough roasted coffee: 1 kg left, 1.25 kg requested");
        assertThatThrownBy(() -> packagingService.create(new CreatePackagingRunRequest(null, pouch.id(), roast.roastedCoffeeLotId(),
                StockFixtures.ROASTED.minusDays(1), 1, new BigDecimal("0.250"))))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("before the roast date");
    }

    @Test
    void shouldEmptyTheLotAndRefuseATakenCode() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        ProductResponse pouch = product(250);
        String code = "PK-MANUAL-" + UUID.randomUUID().toString().substring(0, 8);

        packagingService.create(new CreatePackagingRunRequest(code, pouch.id(), roast.roastedCoffeeLotId(), PACKED, 4, new BigDecimal("1.000")));

        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).status().name()).isEqualTo("DEPLETED");
        assertThatThrownBy(() -> packagingService.create(new CreatePackagingRunRequest(code.toLowerCase(), pouch.id(),
                roast.roastedCoffeeLotId(), PACKED, 1, new BigDecimal("0.250"))))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void shouldLetOnlyOneOfTwoConcurrentPackagingsTakeTheLastCoffee() throws Exception {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        ProductResponse pouch = product(250);
        CountDownLatch start = new CountDownLatch(1);
        Callable<PackagingRunResponse> packThree = () -> {
            start.await();
            return packagingService.create(request(pouch, roast, 3, "0.750"));
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<PackagingRunResponse> first = executor.submit(packThree);
            Future<PackagingRunResponse> second = executor.submit(packThree);
            start.countDown();

            List<Throwable> failures = new java.util.ArrayList<>();
            for (Future<PackagingRunResponse> future : List.of(first, second)) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
            assertThat(failures).singleElement().isInstanceOf(BusinessRuleViolationException.class);
        } finally {
            executor.shutdownNow();
        }
        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).remainingWeightKg()).isEqualByComparingTo("0.250");
    }

    @Test
    void shouldOfferOnlyActiveProductsForPackaging() {

        ProductResponse active = product(100);
        ProductResponse retired = product(200);
        productService.update(retired.id(), new UpdateProductRequest(retired.price(), false));

        assertThat(packagingService.findPackableProducts()).extracting(PackableProductResponse::id)
                .contains(active.id())
                .doesNotContain(retired.id());
    }

    private ProductResponse product(int netWeightG) {
        return productService.create(new CreateProductRequest("Pouch " + UUID.randomUUID().toString().substring(0, 8), netWeightG,
                Grind.BEAN, new BigDecimal("85000")));
    }

    private static CreatePackagingRunRequest request(ProductResponse product, RoastingBatchResponse roast, int pcs, String usedKg) {
        return new CreatePackagingRunRequest(null, product.id(), roast.roastedCoffeeLotId(), PACKED, pcs, new BigDecimal(usedKg));
    }
}
