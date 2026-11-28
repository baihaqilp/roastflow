package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.model.dto.LotMismatch;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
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
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StockWeighingIntegrationTest {

    private static final LocalDate SORTED = LocalDate.of(2026, 10, 15);

    @Autowired private GreenBeanLotService greenBeanLotService;
    @Autowired private RoastingBatchService roastingBatchService;
    @Autowired private RoastedCoffeeLotService roastedCoffeeLotService;
    @Autowired private InventoryReconciliationService reconciliationService;
    @Autowired private InventoryTransactionRepository inventoryTransactionRepository;
    @Autowired private SupplierRepository supplierRepository;
    @Autowired private FarmRepository farmRepository;
    @Autowired private CoffeeVarietyRepository coffeeVarietyRepository;
    @Autowired private PurchaseRepository purchaseRepository;

    @Test
    void shouldRecordMoistureLossBeforeRoastingAndKeepLedgerReconciled() {

        UUID goodLotId = goodLot(new BigDecimal("10.000"));

        WeighingResponse weighing = greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(10), new BigDecimal("9.600"), AdjustmentReason.MOISTURE_LOSS, "Before roasting"));

        assertThat(weighing.recordedWeightKg()).isEqualByComparingTo("10.000");
        assertThat(weighing.differenceKg()).isEqualByComparingTo("-0.400");
        assertThat(greenBeanLotService.findById(goodLotId).remainingWeightKg()).isEqualByComparingTo("9.600");
        assertThat(lastEntry(goodLotId).getTransactionType()).isEqualTo(InventoryTransactionType.ADJUSTMENT_OUT);
        assertThat(lastEntry(goodLotId).getQuantityKg()).isEqualByComparingTo("0.400");
        assertThat(mismatchesFor(goodLotId)).isEmpty();
        assertThat(greenBeanLotService.findWeighings(goodLotId)).singleElement()
                .satisfies(found -> assertThat(found.reason()).isEqualTo(AdjustmentReason.MOISTURE_LOSS));
    }

    @Test
    void shouldRecordMatchingWeighingWithoutLedgerEntry() {

        UUID goodLotId = goodLot(new BigDecimal("5.000"));
        int entriesBefore = inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(goodLotId).size();

        greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(1), new BigDecimal("5.000"), AdjustmentReason.OTHER, "Monthly stock count"));

        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(goodLotId)).hasSize(entriesBefore);
        assertThat(greenBeanLotService.findWeighings(goodLotId)).hasSize(1);
    }

    @Test
    void shouldCorrectAnUnderRecordedLotUpToItsInitialWeight() {

        UUID goodLotId = goodLot(new BigDecimal("5.000"));
        greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(1), new BigDecimal("4.500"), AdjustmentReason.SPILLAGE, null));

        greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(2), new BigDecimal("4.800"), AdjustmentReason.INPUT_ERROR, "Bag was weighed without its lid"));

        assertThat(lastEntry(goodLotId).getTransactionType()).isEqualTo(InventoryTransactionType.ADJUSTMENT_IN);
        assertThat(mismatchesFor(goodLotId)).isEmpty();
        assertThatThrownBy(() -> greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(3), new BigDecimal("5.001"), AdjustmentReason.INPUT_ERROR, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Measured weight cannot exceed the lot's initial weight 5 kg");
    }

    @Test
    void shouldDepleteLotWhenNothingIsLeftOnTheScale() {

        UUID goodLotId = goodLot(new BigDecimal("2.000"));

        greenBeanLotService.recordWeighing(goodLotId, new RecordWeighingRequest(
                SORTED.plusDays(1), BigDecimal.ZERO, AdjustmentReason.SPILLAGE, "Bag torn"));

        assertThat(greenBeanLotService.findById(goodLotId).status()).isEqualTo(GreenBeanLotStatus.DEPLETED);
    }

    @Test
    void shouldReweighRoastedCoffeeAfterRoastingAndKeepLedgerReconciled() {

        UUID goodLotId = goodLot(new BigDecimal("5.000"));
        RoastingBatchResponse roast = roastingBatchService.create(new CreateRoastingBatchRequest(
                code("RB"), goodLotId, SORTED.plusDays(2), new BigDecimal("2.000"), new BigDecimal("1.620"),
                RoastLevel.MEDIUM, null));

        WeighingResponse weighing = roastedCoffeeLotService.recordWeighing(roast.roastedCoffeeLotId(), new RecordWeighingRequest(
                SORTED.plusDays(5), new BigDecimal("1.600"), AdjustmentReason.MOISTURE_LOSS, "After degassing"));

        assertThat(weighing.differenceKg()).isEqualByComparingTo("-0.020");
        assertThat(roastingBatchService.findById(roast.id()).roastedRemainingWeightKg()).isEqualByComparingTo("1.600");
        assertThat(lastEntry(roast.roastedCoffeeLotId()).getTransactionType()).isEqualTo(InventoryTransactionType.ADJUSTMENT_OUT);
        assertThat(mismatchesFor(roast.roastedCoffeeLotId())).isEmpty();
        assertThatThrownBy(() -> roastedCoffeeLotService.recordWeighing(roast.roastedCoffeeLotId(), new RecordWeighingRequest(
                SORTED.plusDays(1), new BigDecimal("1.600"), AdjustmentReason.OTHER, null)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Weighed date cannot be before the roast date " + SORTED.plusDays(2));
    }

    private InventoryTransaction lastEntry(UUID lotId) {
        List<InventoryTransaction> entries = inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(lotId);
        return entries.getLast();
    }

    private List<LotMismatch> mismatchesFor(UUID lotId) {
        return reconciliationService.reconcile().mismatches().stream().filter(m -> m.lotId().equals(lotId)).toList();
    }

    private UUID goodLot(BigDecimal weightKg) {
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
        UUID sourceId = greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), code("SRC"), weightKg, ProcessingMethod.NATURAL, LocalDate.of(2026, 9, 20))).id();
        return greenBeanLotService.sort(sourceId, new SortGreenBeanLotRequest(
                SORTED, weightKg, weightKg, BigDecimal.ZERO, code("GOOD"), null, null)).goodLotId();
    }

    private static String code(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
