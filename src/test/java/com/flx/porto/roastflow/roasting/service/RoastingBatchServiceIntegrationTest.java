package com.flx.porto.roastflow.roasting.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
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
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.repository.RoastingBatchRepository;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class RoastingBatchServiceIntegrationTest {

    private static final LocalDate SORTED = LocalDate.of(2026, 10, 15);
    private static final LocalDate ROASTED = LocalDate.of(2026, 10, 20);

    @Autowired
    private RoastingBatchService roastingBatchService;

    @Autowired
    private GreenBeanLotService greenBeanLotService;

    @Autowired
    private RoastingBatchRepository roastingBatchRepository;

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
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void shouldRoastGoodLotAndRecordBothLedgerEntries() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("10.000"));

        RoastingBatchResponse batch = roastingBatchService.create(request(goodLotId, "1.250", "1.010"));

        assertThat(batch.roastLossKg()).isEqualByComparingTo("0.240");
        assertThat(batch.roastLossPercent()).isEqualByComparingTo("19.20");
        assertThat(greenBeanLotService.findById(goodLotId).remainingWeightKg()).isEqualByComparingTo("8.750");
        assertThat(inventoryTransactionRepository.findByReferenceId(batch.id()))
                .extracting(InventoryTransaction::getLotType, InventoryTransaction::getTransactionType)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_ROASTING),
                        org.assertj.core.groups.Tuple.tuple(InventoryLotType.ROASTED_COFFEE, InventoryTransactionType.IN));
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(batch.roastedCoffeeLotId()))
                .singleElement()
                .satisfies(entry -> assertThat(entry.getQuantityKg()).isEqualByComparingTo("1.010"));
        assertThat(roastingBatchService.findById(batch.id()).roastedRemainingWeightKg()).isEqualByComparingTo("1.010");
    }

    @Test
    void shouldGenerateTheBatchCodeFromTheRoastYearWhenNoneIsTyped() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("5.000"));

        RoastingBatchResponse batch = roastingBatchService.create(new CreateRoastingBatchRequest(null, goodLotId, ROASTED,
                new BigDecimal("1.000"), new BigDecimal("0.800"), RoastLevel.LIGHT, null));

        assertThat(batch.batchCode()).matches("RB-" + ROASTED.getYear() + "-\\d{4}");
    }

    @Test
    void shouldRejectRoastingAnUnsortedLotWithoutTouchingStock() {

        GreenBeanLotResponse unsorted = purchasedLot(new BigDecimal("5.000"));

        assertThatThrownBy(() -> roastingBatchService.create(request(unsorted.id(), "1.000", "0.800")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only GOOD lots can be roasted; sort the lot first");

        assertThat(greenBeanLotService.findById(unsorted.id()).remainingWeightKg()).isEqualByComparingTo("5.000");
    }

    @Test
    void shouldRollBackGreenBeanConsumptionWhenRoastedWeightIsInvalid() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("4.000"));

        assertThatThrownBy(() -> roastingBatchService.create(request(goodLotId, "1.000", "1.000")))
                .isInstanceOf(BusinessRuleViolationException.class);

        // The lot was decreased before the batch rejected its weights; the transaction must undo it.
        assertThat(greenBeanLotService.findById(goodLotId).remainingWeightKg()).isEqualByComparingTo("4.000");
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(goodLotId)).hasSize(1);
    }

    @Test
    void shouldRejectRoastingMoreThanRemains() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("1.000"));

        assertThatThrownBy(() -> roastingBatchService.create(request(goodLotId, "1.001", "0.800")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Quantity exceeds remaining green bean lot weight");
    }

    @Test
    void shouldRejectDuplicateBatchCodeIgnoringCase() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("5.000"));
        CreateRoastingBatchRequest first = request(goodLotId, "1.000", "0.800");
        roastingBatchService.create(first);

        assertThatThrownBy(() -> roastingBatchService.create(new CreateRoastingBatchRequest(
                first.batchCode().toLowerCase(), goodLotId, ROASTED, new BigDecimal("1.000"), new BigDecimal("0.800"),
                RoastLevel.LIGHT, null)))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(greenBeanLotService.findById(goodLotId).status()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
    }

    @Test
    void shouldRejectRoastHeavierThanItsInputAtDatabaseLevel() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("5.000"));

        assertThatThrownBy(() -> jdbcTemplate.update("""
                        insert into roasting_batches (batch_code, green_bean_lot_id, roast_date, input_weight_kg, output_weight_kg, roast_level)
                        values (?, ?, date '2026-10-20', 1, 1.2, 'MEDIUM')""", code("RB"), goodLotId))
                .hasStackTraceContaining("chk_roasting_batches_output_weight");
        assertThat(roastingBatchRepository.findAll()).noneMatch(batch -> batch.getGreenBeanLot().getId().equals(goodLotId));
    }

    // Equal statement counts for a 1-row and a 3-row page mean the roasted lots are not loaded one per batch.
    @Test
    void shouldListRoastingBatchesWithoutExtraQueriesPerRow() {

        UUID goodLotId = sortedGoodLot(new BigDecimal("10.000"));
        for (int i = 0; i < 3; i++) {
            roastingBatchService.create(request(goodLotId, "1.000", "0.800"));
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            PageResponse<RoastingBatchResponse> oneRow = roastingBatchService.findAll(new PageQuery(0, 1));
            long oneRowStatements = statistics.getPrepareStatementCount();
            statistics.clear();
            PageResponse<RoastingBatchResponse> threeRows = roastingBatchService.findAll(new PageQuery(0, 3));
            long threeRowStatements = statistics.getPrepareStatementCount();

            assertThat(threeRowStatements).isEqualTo(oneRowStatements);
            assertThat(oneRow.content()).hasSize(1);
            assertThat(threeRows.content()).hasSize(3)
                    .allSatisfy(batch -> assertThat(batch.roastedCoffeeLotId()).isNotNull());
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private static CreateRoastingBatchRequest request(UUID lotId, String inputKg, String outputKg) {
        return new CreateRoastingBatchRequest(code("RB"), lotId, ROASTED, new BigDecimal(inputKg), new BigDecimal(outputKg),
                RoastLevel.MEDIUM, "Drop at 205 C");
    }

    private UUID sortedGoodLot(BigDecimal weightKg) {
        GreenBeanLotResponse source = purchasedLot(weightKg);
        return greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                SORTED, weightKg, weightKg, BigDecimal.ZERO, code("GOOD"), null, null)).goodLotId();
    }

    private GreenBeanLotResponse purchasedLot(BigDecimal weightKg) {
        String suffix = UUID.randomUUID().toString();
        Purchase purchase = purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Medan")),
                farmRepository.save(new Farm("Farm " + suffix, "Aceh Tengah")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                LocalDate.of(2026, 9, 25),
                new BigDecimal("120000"),
                weightKg,
                PurchaseCommodity.GREEN_BEAN
        ));
        return greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), code("SRC"), weightKg, ProcessingMethod.NATURAL, LocalDate.of(2026, 9, 20)));
    }

    private static String code(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
