package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateOrderRequest;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.model.dto.PaySaleRequest;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleLineRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleListItemResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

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
@Import({TestcontainersConfiguration.class, StockFixtures.class})
class OrderIntegrationTest {

    private static final LocalDate PACKED = StockFixtures.ROASTED.plusDays(1);
    private static final LocalDate ORDERED = LocalDate.of(2026, 11, 25);
    // The summary check needs a day no other test in this class sells on.
    private static final LocalDate SUMMARY_DAY = LocalDate.of(2026, 11, 24);

    @Autowired private SaleService saleService;
    @Autowired private PackagingService packagingService;
    @Autowired private ProductService productService;
    @Autowired private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired private InventoryReconciliationService reconciliationService;
    @Autowired private StockFixtures stock;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void shouldHoldStockFromTheMomentAnOrderIsTakenThroughPaymentAndCompletion() {

        Packed packed = packed(3);

        SaleResponse order = saleService.createOrder(order(packed, 2, "15000", SUMMARY_DAY));

        assertThat(order.channel()).isEqualTo(SaleChannel.ORDER);
        assertThat(order.status()).isEqualTo(SaleStatus.RESERVED);
        assertThat(order.total()).isEqualByComparingTo("185000");
        assertThat(order.paymentMethod()).isNull();
        assertThat(packagingService.findById(packed.run().id()).remainingPcs()).isEqualTo(1);
        assertThat(inventoryTransactionRepository.findByReferenceId(order.id()))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.OUT_SALE);
        assertThat(saleService.summarize(SUMMARY_DAY, SUMMARY_DAY).saleCount()).isZero();

        SaleResponse paid = saleService.pay(order.id(), new PaySaleRequest(PaymentMethod.CASH, new BigDecimal("200000")));
        assertThat(paid.status()).isEqualTo(SaleStatus.PAID);
        assertThat(paid.changeDue()).isEqualByComparingTo("15000");
        assertThat(saleService.summarize(SUMMARY_DAY, SUMMARY_DAY).total()).isEqualByComparingTo("185000");

        assertThat(saleService.complete(order.id()).status()).isEqualTo(SaleStatus.COMPLETED);
        assertThatThrownBy(() -> saleService.pay(order.id(), new PaySaleRequest(PaymentMethod.QRIS, null)))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(saleService.findAll(new PageQuery(0, 100), null, SaleChannel.ORDER, SaleStatus.COMPLETED).content())
                .extracting(SaleListItemResponse::id).contains(order.id());
        assertThat(saleService.findAll(new PageQuery(0, 100), SUMMARY_DAY, SaleChannel.WALK_IN, null).content())
                .extracting(SaleListItemResponse::id).doesNotContain(order.id());
    }

    @Test
    void shouldReturnTheStockWhenAPaidOrderIsCanceled() {

        Packed packed = packed(2);
        SaleResponse order = saleService.createOrder(order(packed, 2, null, ORDERED));
        saleService.pay(order.id(), new PaySaleRequest(PaymentMethod.TRANSFER, null));

        saleService.cancel(order.id(), new CancelSaleRequest(ORDERED, "Pembeli batal"));

        assertThat(packagingService.findById(packed.run().id()).remainingPcs()).isEqualTo(2);
        assertThat(reconciliationService.reconcile().mismatches()).noneMatch(mismatch -> mismatch.lotId().equals(packed.run().id()));
        assertThatThrownBy(() -> saleService.complete(order.id())).isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldPayAnOrderOnlyOnceWhenTwoCashiersPressAtTheSameTime() throws Exception {

        SaleResponse order = saleService.createOrder(order(packed(1), 1, null, ORDERED));
        CountDownLatch start = new CountDownLatch(1);
        Callable<SaleResponse> pay = () -> {
            start.await();
            return saleService.pay(order.id(), new PaySaleRequest(PaymentMethod.QRIS, null));
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Throwable> failures = new java.util.ArrayList<>();
        try {
            List<Future<SaleResponse>> futures = List.of(executor.submit(pay), executor.submit(pay));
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

        assertThat(failures).singleElement().isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldKeepTheDueDateAndPurchaseOrderForTheInvoiceAndGuardThemInTheDatabase() {

        Packed packed = packed(2);
        CreateOrderRequest base = order(packed, 1, null, ORDERED);
        SaleResponse order = saleService.createOrder(new CreateOrderRequest(base.saleDate(), base.lines(), null, null, null,
                base.customerName(), base.customerPhone(), base.customerAddress(), ORDERED.plusDays(7), " WA/2026/11/25/01 "));

        SaleResponse reread = saleService.findById(order.id());
        assertThat(reread.dueDate()).isEqualTo(ORDERED.plusDays(7));
        assertThat(reread.purchaseOrderRef()).isEqualTo("WA/2026/11/25/01");

        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE sales SET due_date = sale_date - 1 WHERE id = ?", order.id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_sales_due_date");
        // A walk-in sale is paid on the spot and never carries invoice terms.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE sales SET channel = 'WALK_IN', status = 'COMPLETED', payment_method = 'TRANSFER' WHERE id = ?", order.id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_sales_invoice_fields_order_only");
    }

    private record Packed(ProductResponse product, PackagingRunResponse run) {
    }

    private Packed packed(int pcs) {
        RoastingBatchResponse roast = stock.roasted("2.500", "2.000");
        ProductResponse product = productService.create(new CreateProductRequest("Order " + UUID.randomUUID().toString().substring(0, 8),
                250, Grind.GROUND, new BigDecimal("85000")));
        PackagingRunResponse run = packagingService.create(new CreatePackagingRunRequest(null, product.id(), roast.roastedCoffeeLotId(),
                PACKED, pcs, BigDecimal.valueOf(250L * pcs, 3)));
        return new Packed(product, run);
    }

    private static CreateOrderRequest order(Packed packed, int pcs, String shipping, LocalDate date) {
        return new CreateOrderRequest(date, List.of(new SaleLineRequest(SaleLineType.PACKAGED, packed.product().id(), BigDecimal.valueOf(pcs))),
                null, null, shipping == null ? null : new BigDecimal(shipping), "Bu Rina", "0812-3456-789", "Jl. Melati 3, Banjarnegara", null, null);
    }
}
