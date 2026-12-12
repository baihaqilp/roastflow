package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleLineRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.model.dto.SellableResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateProductRequest;
import com.flx.porto.roastflow.sales.repository.PackagingRunRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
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
class SaleIntegrationTest {

    private static final LocalDate FIRST_PACK = StockFixtures.ROASTED.plusDays(1);
    private static final LocalDate SECOND_PACK = StockFixtures.ROASTED.plusDays(2);
    private static final LocalDate SOLD = StockFixtures.ROASTED.plusDays(5);

    @Autowired private SaleService saleService;
    @Autowired private PackagingService packagingService;
    @Autowired private ProductService productService;
    @Autowired private BulkPriceService bulkPriceService;
    @Autowired private RoastedCoffeeLotService roastedCoffeeLotService;
    @Autowired private GreenBeanLotService greenBeanLotService;
    @Autowired private PackagingRunRepository packagingRunRepository;
    @Autowired private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired private InventoryReconciliationService reconciliationService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private StockFixtures stock;

    @Test
    void shouldSellPiecesFifoAcrossRunsAndLooseLotsWithOneLedgerEntryPerSource() {

        RoastingBatchResponse roast = stock.roasted("5.000", "4.000");
        ProductResponse pouch = product(250, "85000");
        PackagingRunResponse older = pack(pouch, roast, FIRST_PACK, 2);
        PackagingRunResponse newer = pack(pouch, roast, SECOND_PACK, 5);
        bulkPriceService.set(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId(), new BigDecimal("320000"));
        GreenBeanSortingResponse sorting = stock.sorted("6.000", "1.000");
        bulkPriceService.set(BulkLotType.GREEN_BEAN, sorting.goodLotId(), new BigDecimal("150000"));

        SaleResponse sale = saleService.create(new CreateSaleRequest(SOLD, List.of(
                new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), new BigDecimal("3")),
                new SaleLineRequest(SaleLineType.ROASTED_BULK, roast.roastedCoffeeLotId(), new BigDecimal("0.333")),
                new SaleLineRequest(SaleLineType.GREEN_BEAN_BULK, sorting.goodLotId(), new BigDecimal("1.200"))),
                new BigDecimal("10000"), "Langganan", PaymentMethod.CASH, new BigDecimal("700000")));

        assertThat(sale.code()).matches("INV-" + SOLD.getYear() + "-\\d{5}");
        assertThat(sale.status()).isEqualTo(SaleStatus.COMPLETED);
        // 3 x 85000 + 0.333 x 320000 (106560.00) + 1.2 x 150000 = 541560.00, minus 10000.
        assertThat(sale.subtotal()).isEqualByComparingTo("541560.00");
        assertThat(sale.total()).isEqualByComparingTo("531560.00");
        assertThat(sale.changeDue()).isEqualByComparingTo("168440.00");
        assertThat(sale.lines().getFirst().allocations())
                .extracting(SaleResponse.SaleAllocationResponse::lotCode, SaleResponse.SaleAllocationResponse::pcs)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(older.code(), 2), org.assertj.core.groups.Tuple.tuple(newer.code(), 1));
        assertThat(packagingService.findById(older.id()).status().name()).isEqualTo("DEPLETED");
        assertThat(packagingService.findById(newer.id()).remainingPcs()).isEqualTo(4);
        assertThat(inventoryTransactionRepository.findByReferenceId(sale.id()))
                .extracting(InventoryTransaction::getLotType, InventoryTransaction::getTransactionType)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.PACKAGED_COFFEE, InventoryTransactionType.OUT_SALE),
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.PACKAGED_COFFEE, InventoryTransactionType.OUT_SALE),
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.ROASTED_COFFEE, InventoryTransactionType.OUT_SALE),
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_SALE));
        assertBalanced(older.id(), newer.id(), roast.roastedCoffeeLotId(), sorting.goodLotId());
    }

    @Test
    void shouldSellDefectAsRejectAtItsOwnPriceAndPutItBackOnCancel() {

        GreenBeanSortingResponse sorting = stock.sorted("6.000", "2.000");
        GreenBeanLotResponse defect = greenBeanLotService.findById(sorting.defectLotId());
        bulkPriceService.set(BulkLotType.GREEN_BEAN, defect.id(), new BigDecimal("30000"));

        assertThat(saleService.findSellable().lots()).filteredOn(lot -> lot.lotId().equals(defect.id())).singleElement()
                .satisfies(lot -> assertThat(lot.grade()).isEqualTo(GreenBeanGrade.DEFECT));
        SaleResponse sale = sell(SaleLineType.GREEN_BEAN_BULK, defect.id(), "1.500");

        assertThat(sale.lines().getFirst().description()).isEqualTo("Green bean reject " + defect.lotCode());
        assertThat(sale.total()).isEqualByComparingTo("45000.00");
        assertThat(greenBeanLotService.findById(defect.id()).remainingWeightKg()).isEqualByComparingTo("0.500");
        assertThat(inventoryTransactionRepository.findByReferenceId(sale.id()))
                .extracting(InventoryTransaction::getLotType, InventoryTransaction::getTransactionType)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_SALE));
        assertBalanced(defect.id());

        saleService.cancel(sale.id(), new CancelSaleRequest(SOLD, "Salah timbang"));
        assertThat(greenBeanLotService.findById(defect.id()).remainingWeightKg()).isEqualByComparingTo("2.000");
        assertBalanced(defect.id());
    }

    @Test
    void shouldReturnEveryPieceAndKiloOnCancelAndRefuseASecondCancel() {

        RoastingBatchResponse roast = stock.roasted("3.000", "2.400");
        ProductResponse pouch = product(250, "85000");
        PackagingRunResponse run = pack(pouch, roast, FIRST_PACK, 4);
        bulkPriceService.set(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId(), new BigDecimal("320000"));
        SaleResponse sale = saleService.create(new CreateSaleRequest(SOLD, List.of(
                new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), new BigDecimal("4")),
                new SaleLineRequest(SaleLineType.ROASTED_BULK, roast.roastedCoffeeLotId(), new BigDecimal("0.400"))),
                null, null, PaymentMethod.QRIS, null));

        SaleResponse canceled = saleService.cancel(sale.id(), new CancelSaleRequest(SOLD, "Pembeli batal"));

        assertThat(canceled.status()).isEqualTo(SaleStatus.CANCELED);
        assertThat(packagingService.findById(run.id()).remainingPcs()).isEqualTo(4);
        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).remainingWeightKg()).isEqualByComparingTo("1.400");
        assertThat(inventoryTransactionRepository.findByReferenceId(sale.id()))
                .filteredOn(entry -> entry.getTransactionType() == InventoryTransactionType.IN)
                .hasSize(2)
                .allSatisfy(entry -> assertThat(entry.getReferenceType()).isEqualTo("SALE_CANCELLATION"));
        assertBalanced(run.id(), roast.roastedCoffeeLotId());
        assertThatThrownBy(() -> saleService.cancel(sale.id(), new CancelSaleRequest(SOLD, "Lagi")))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(packagingService.findById(run.id()).remainingPcs()).isEqualTo(4);
    }

    @Test
    void shouldRollBackEveryLineWhenOneCannotBeFilled() {

        RoastingBatchResponse roast = stock.roasted("3.000", "2.400");
        ProductResponse pouch = product(250, "85000");
        PackagingRunResponse run = pack(pouch, roast, FIRST_PACK, 2);
        bulkPriceService.set(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId(), new BigDecimal("320000"));

        assertThatThrownBy(() -> saleService.create(new CreateSaleRequest(SOLD, List.of(
                new SaleLineRequest(SaleLineType.ROASTED_BULK, roast.roastedCoffeeLotId(), new BigDecimal("0.500")),
                new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), new BigDecimal("3"))),
                null, null, PaymentMethod.TRANSFER, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Only 2 pcs");

        assertThat(packagingService.findById(run.id()).remainingPcs()).isEqualTo(2);
        assertThat(roastedCoffeeLotService.findSummary(roast.roastedCoffeeLotId()).remainingWeightKg()).isEqualByComparingTo("1.900");
    }

    @Test
    void shouldRefuseWhatTheCashierMayNotSell() {

        RoastingBatchResponse roast = stock.roasted("3.000", "2.400");
        ProductResponse pouch = product(250, "85000");
        pack(pouch, roast, FIRST_PACK, 2);
        UUID unsorted = stock.unsortedLot("3.000").id();
        // Written past the service, which would refuse a price on an unsorted lot; the sale must still refuse to sell it.
        jdbcTemplate.update("INSERT INTO bulk_prices (green_bean_lot_id, price_per_kg) VALUES (?, 1000)", unsorted);

        assertThatThrownBy(() -> sell(SaleLineType.ROASTED_BULK, roast.roastedCoffeeLotId(), "0.100"))
                .hasMessageContaining("no sale price");
        assertThatThrownBy(() -> sell(SaleLineType.GREEN_BEAN_BULK, unsorted, "0.100"))
                .hasMessageContaining("is UNSORTED");
        assertThatThrownBy(() -> sell(SaleLineType.PACKAGED, pouch.id(), "1.5"))
                .hasMessageContaining("whole pieces");
        assertThatThrownBy(() -> saleService.create(new CreateSaleRequest(FIRST_PACK.minusDays(1),
                List.of(new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), BigDecimal.ONE)), null, null, PaymentMethod.QRIS, null)))
                .hasMessageContaining("Only 0 pcs");
        productService.update(pouch.id(), new UpdateProductRequest(pouch.price(), false));
        assertThatThrownBy(() -> sell(SaleLineType.PACKAGED, pouch.id(), "1"))
                .hasMessageContaining("not on sale");
    }

    @Test
    void shouldLetOnlyOneOfTwoConcurrentSalesTakeTheLastPiece() throws Exception {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        ProductResponse pouch = product(250, "85000");
        PackagingRunResponse run = pack(pouch, roast, FIRST_PACK, 1);
        CountDownLatch start = new CountDownLatch(1);
        Callable<SaleResponse> sellOne = () -> {
            start.await();
            return sell(SaleLineType.PACKAGED, pouch.id(), "1");
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Throwable> failures = new ArrayList<>();
        try {
            List<Future<SaleResponse>> futures = List.of(executor.submit(sellOne), executor.submit(sellOne));
            start.countDown();
            for (Future<SaleResponse> future : futures) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(failures).singleElement().isInstanceOf(BusinessRuleViolationException.class);
        assertThat(packagingRunRepository.findById(run.id()).orElseThrow().getRemainingPcs()).isZero();
        assertBalanced(run.id());
    }

    @Test
    void shouldListOnlyPricedStockAsSellableAndSumOnlyPaidSalesPerDay() {

        RoastingBatchResponse roast = stock.roasted("3.000", "2.400");
        ProductResponse pouch = product(250, "85000");
        ProductResponse unpacked = product(100, "30000");
        pack(pouch, roast, FIRST_PACK, 3);
        GreenBeanSortingResponse unpriced = stock.sorted("2.000", "0");
        LocalDate day = LocalDate.of(2026, 11, 20);

        SellableResponse sellable = saleService.findSellable();
        assertThat(sellable.products()).extracting(SellableResponse.SellableProduct::productId).contains(pouch.id()).doesNotContain(unpacked.id());
        assertThat(sellable.products()).filteredOn(product -> product.productId().equals(pouch.id()))
                .singleElement().satisfies(product -> assertThat(product.availablePcs()).isEqualTo(3));
        assertThat(sellable.lots()).extracting(SellableResponse.SellableLot::lotId)
                .doesNotContain(roast.roastedCoffeeLotId(), unpriced.goodLotId());

        SaleResponse kept = saleService.create(new CreateSaleRequest(day, List.of(new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), BigDecimal.ONE)),
                null, null, PaymentMethod.CASH, new BigDecimal("85000")));
        SaleResponse dropped = saleService.create(new CreateSaleRequest(day, List.of(new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), BigDecimal.ONE)),
                null, null, PaymentMethod.QRIS, null));
        saleService.cancel(dropped.id(), new CancelSaleRequest(day, "Salah input"));

        SaleSummaryResponse summary = saleService.summarize(day, day);
        assertThat(summary.saleCount()).isEqualTo(1);
        assertThat(summary.total()).isEqualByComparingTo(kept.total());
        assertThat(summary.days().getFirst().totalByMethod()).containsOnlyKeys(PaymentMethod.CASH);
        assertThatThrownBy(() -> saleService.summarize(day, day.minusDays(1))).isInstanceOf(BusinessRuleViolationException.class);
        assertThat(saleService.findAll(new com.flx.porto.roastflow.common.pagination.PageQuery(0, 100), day, null, null).content())
                .extracting(item -> item.id()).contains(kept.id(), dropped.id());
    }

    private SaleResponse sell(SaleLineType type, UUID sourceId, String quantity) {
        return saleService.create(new CreateSaleRequest(SOLD, List.of(new SaleLineRequest(type, sourceId, new BigDecimal(quantity))),
                null, null, PaymentMethod.QRIS, null));
    }

    private void assertBalanced(UUID... lotIds) {
        Set<UUID> ids = Set.of(lotIds);
        assertThat(reconciliationService.reconcile().mismatches()).noneMatch(mismatch -> ids.contains(mismatch.lotId()));
    }

    private ProductResponse product(int netWeightG, String price) {
        return productService.create(new CreateProductRequest("Pouch " + UUID.randomUUID().toString().substring(0, 8), netWeightG,
                Grind.BEAN, new BigDecimal(price)));
    }

    private PackagingRunResponse pack(ProductResponse product, RoastingBatchResponse roast, LocalDate packedDate, int pcs) {
        BigDecimal used = BigDecimal.valueOf((long) product.netWeightG() * pcs, 3);
        return packagingService.create(new CreatePackagingRunRequest(null, product.id(), roast.roastedCoffeeLotId(), packedDate, pcs, used));
    }
}
