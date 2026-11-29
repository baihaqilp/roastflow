package com.flx.porto.roastflow.greenbean.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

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
class GreenBeanLotServiceIntegrationTest {

    @Autowired
    private GreenBeanLotService greenBeanLotService;

    @Autowired
    private CherryLotService cherryLotService;

    @Autowired
    private GreenBeanLotRepository greenBeanLotRepository;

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

    @Test
    void shouldCreatePurchasedGreenBeanLotWithInventoryInEntry() {

        Purchase purchase = createPurchase(PurchaseCommodity.GREEN_BEAN, new BigDecimal("30.000"));

        GreenBeanLotResponse lot = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), uniqueCode(), new BigDecimal("30.000"), ProcessingMethod.HONEY, null));

        assertThat(lot.purchaseId()).isEqualTo(purchase.getId());
        assertThat(lot.processingMethod()).isEqualTo(ProcessingMethod.HONEY);
        assertThat(lot.restingEndDate()).isEqualTo(LocalDate.of(2026, 10, 24));

        List<InventoryTransaction> ledger = inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(lot.id());
        assertThat(ledger).hasSize(1);
        assertThat(ledger.getFirst().getLotType()).isEqualTo(InventoryLotType.GREEN_BEAN);
        assertThat(ledger.getFirst().getTransactionType()).isEqualTo(InventoryTransactionType.IN);
        assertThat(ledger.getFirst().getQuantityKg()).isEqualByComparingTo("30.000");
        assertThat(ledger.getFirst().getReferenceType()).isEqualTo("PURCHASE");
        assertThat(ledger.getFirst().getReferenceId()).isEqualTo(purchase.getId());
    }

    @Test
    void shouldRejectGreenBeanLotFromCherryPurchase() {

        Purchase purchase = createPurchase(PurchaseCommodity.CHERRY, new BigDecimal("30.000"));

        assertThatThrownBy(() -> greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), uniqueCode(), new BigDecimal("5.000"), ProcessingMethod.NATURAL, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Purchase is a CHERRY purchase, expected GREEN_BEAN");
    }

    @Test
    void shouldRejectCherryLotFromGreenBeanPurchase() {

        Purchase purchase = createPurchase(PurchaseCommodity.GREEN_BEAN, new BigDecimal("30.000"));

        assertThatThrownBy(() -> cherryLotService.create(
                new CreateCherryLotRequest(purchase.getId(), uniqueCode(), new BigDecimal("5.000"))))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Purchase is a GREEN_BEAN purchase, expected CHERRY");

        assertThat(inventoryTransactionRepository.findByReferenceId(purchase.getId())).isEmpty();
    }

    @Test
    void shouldAllowOnlyOneOfTwoConcurrentPurchasedLotsThatTogetherExceedPurchaseWeight() throws Exception {

        Purchase purchase = createPurchase(PurchaseCommodity.GREEN_BEAN, new BigDecimal("10.000"));
        CountDownLatch start = new CountDownLatch(1);
        Callable<GreenBeanLotResponse> createSixKgLot = () -> {
            start.await();
            return greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                    purchase.getId(), uniqueCode(), new BigDecimal("6.000"), ProcessingMethod.NATURAL, null));
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        int succeeded = 0;
        int rejected = 0;
        try {
            List<Future<GreenBeanLotResponse>> results = List.of(executor.submit(createSixKgLot), executor.submit(createSixKgLot));
            start.countDown();
            for (Future<GreenBeanLotResponse> result : results) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                    succeeded++;
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOf(BusinessRuleViolationException.class);
                    rejected++;
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(succeeded).isEqualTo(1);
        assertThat(rejected).isEqualTo(1);
        assertThat(greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId())).isEqualByComparingTo("6.000");
    }

    // Null enum parameters in "(:grade is null or ...)" must bind on PostgreSQL, so this runs against the real database.
    @Test
    void shouldFilterLotsByGradeAndStatus() {
        Purchase purchase = createPurchase(PurchaseCommodity.GREEN_BEAN, new BigDecimal("10.000"));
        GreenBeanLotResponse source = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), uniqueCode(), new BigDecimal("10.000"), ProcessingMethod.NATURAL, LocalDate.of(2026, 10, 1)));
        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                LocalDate.of(2026, 10, 20), new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"),
                uniqueCode(), uniqueCode(), null));
        PageQuery page = new PageQuery(0, 100);

        List<GreenBeanLotResponse> roastable = greenBeanLotService.findAll(page, GreenBeanGrade.GOOD, GreenBeanLotStatus.AVAILABLE).content();
        List<GreenBeanLotResponse> depleted = greenBeanLotService.findAll(page, null, GreenBeanLotStatus.DEPLETED).content();
        List<GreenBeanLotResponse> all = greenBeanLotService.findAll(page, null, null).content();

        assertThat(roastable).extracting(GreenBeanLotResponse::id).contains(sorting.goodLotId())
                .doesNotContain(sorting.defectLotId(), source.id());
        assertThat(roastable).allSatisfy(lot -> {
            assertThat(lot.grade()).isEqualTo(GreenBeanGrade.GOOD);
            assertThat(lot.status()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
        });
        assertThat(depleted).extracting(GreenBeanLotResponse::id).contains(source.id());
        assertThat(all).extracting(GreenBeanLotResponse::id).contains(source.id(), sorting.goodLotId(), sorting.defectLotId());
    }

    private Purchase createPurchase(PurchaseCommodity commodity, BigDecimal totalWeightKg) {

        String suffix = UUID.randomUUID().toString();
        return purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Medan")),
                farmRepository.save(new Farm("Farm " + suffix, "Aceh Tengah")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                LocalDate.of(2026, 10, 10),
                new BigDecimal("120000"),
                totalWeightKg,
                commodity
        ));
    }

    private static String uniqueCode() {
        return "GB-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
