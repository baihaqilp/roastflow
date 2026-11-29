package com.flx.porto.roastflow.greenbean.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class GreenBeanSortingIntegrationTest {

    private static final LocalDate HULLED = LocalDate.of(2026, 10, 1);
    private static final LocalDate RESTED = LocalDate.of(2026, 10, 15);

    @Autowired
    private GreenBeanLotService greenBeanLotService;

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
    void shouldSplitPartOfLotIntoGoodAndDefectLotsWithBalancedLedger() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("30.000"));

        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("20.000"), new BigDecimal("15.500"), new BigDecimal("4.000"),
                code("GOOD"), code("DEF"), "Hand sorted"));

        assertThat(sorting.unaccountedWeightKg()).isEqualByComparingTo("0.500");
        assertThat(greenBeanLotService.findById(source.id()).remainingWeightKg()).isEqualByComparingTo("10.000");
        GreenBeanLotResponse good = greenBeanLotService.findById(sorting.goodLotId());
        assertThat(good.grade()).isEqualTo(GreenBeanGrade.GOOD);
        assertThat(good.sourceSortingId()).isEqualTo(sorting.id());
        assertThat(good.processingMethod()).isEqualTo(ProcessingMethod.NATURAL);
        assertThat(greenBeanLotService.findById(sorting.defectLotId()).initialWeightKg()).isEqualByComparingTo("4.000");

        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(source.id()))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.IN, InventoryTransactionType.OUT_SORTING);
        assertThat(inventoryTransactionRepository.findByReferenceId(sorting.id()))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactlyInAnyOrder(InventoryTransactionType.OUT_SORTING, InventoryTransactionType.IN, InventoryTransactionType.IN);
        assertThat(greenBeanLotService.findSortings(source.id())).singleElement()
                .satisfies(found -> assertThat(found.goodLotId()).isEqualTo(sorting.goodLotId()));
    }

    @Test
    void shouldCreateOnlyGoodLotWhenNothingIsDefect() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("10.000"));

        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, code("GOOD"), null, null));

        assertThat(sorting.defectLotId()).isNull();
        assertThat(greenBeanLotService.findById(source.id()).status()).isEqualTo(GreenBeanLotStatus.DEPLETED);
    }

    @Test
    void shouldNumberGeneratedSortedLotCodesPerParentLot() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("10.000"));

        GreenBeanSortingResponse first = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("5.000"), new BigDecimal("4.000"), new BigDecimal("1.000"), null, " ", null));
        GreenBeanSortingResponse second = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("5.000"), new BigDecimal("4.500"), new BigDecimal("0.500"), null, null, null));

        assertThat(greenBeanLotService.findById(first.goodLotId()).lotCode()).isEqualTo(source.lotCode() + "-G1");
        assertThat(greenBeanLotService.findById(first.defectLotId()).lotCode()).isEqualTo(source.lotCode() + "-D1");
        assertThat(greenBeanLotService.findById(second.goodLotId()).lotCode()).isEqualTo(source.lotCode() + "-G2");
        assertThat(greenBeanLotService.findById(second.defectLotId()).lotCode()).isEqualTo(source.lotCode() + "-D2");
    }

    @Test
    void shouldRecordWhereDefectBeanWent() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("10.000"));
        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), code("GOOD"), code("DEF"), null));

        greenBeanLotService.dispose(sorting.defectLotId(),
                new DisposeGreenBeanRequest(DispositionType.SOLD, RESTED.plusDays(2), new BigDecimal("3.000"), "Sold to local roaster"));

        assertThat(greenBeanLotService.findById(sorting.defectLotId()).status()).isEqualTo(GreenBeanLotStatus.DEPLETED);
        assertThat(inventoryTransactionRepository.findByLotIdOrderByCreatedAtAsc(sorting.defectLotId()))
                .extracting(InventoryTransaction::getTransactionType)
                .containsExactly(InventoryTransactionType.IN, InventoryTransactionType.OUT_DISPOSAL);
    }

    @Test
    void shouldListDispositionsOfLotInDateOrder() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("10.000"));
        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), code("GOOD"), code("DEF"), null));
        greenBeanLotService.dispose(sorting.defectLotId(),
                new DisposeGreenBeanRequest(DispositionType.GIVEN_AWAY, RESTED.plusDays(3), new BigDecimal("1.000"), null));
        greenBeanLotService.dispose(sorting.defectLotId(),
                new DisposeGreenBeanRequest(DispositionType.SOLD, RESTED.plusDays(2), new BigDecimal("2.000"), "Sold to local roaster"));

        assertThat(greenBeanLotService.findDispositions(sorting.defectLotId()))
                .extracting(GreenBeanDispositionResponse::dispositionType, GreenBeanDispositionResponse::notes)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(DispositionType.SOLD, "Sold to local roaster"),
                        org.assertj.core.groups.Tuple.tuple(DispositionType.GIVEN_AWAY, null));
        assertThat(greenBeanLotService.findDispositions(sorting.goodLotId())).isEmpty();
        assertThatThrownBy(() -> greenBeanLotService.findDispositions(java.util.UUID.randomUUID()))
                .isInstanceOf(com.flx.porto.roastflow.common.exception.ResourceNotFoundException.class);
    }

    @Test
    void shouldTraceSortedPurchasedLotBackToItsPurchase() {

        GreenBeanLotResponse source = purchasedLot(new BigDecimal("10.000"));
        GreenBeanSortingResponse sorting = greenBeanLotService.sort(source.id(), new SortGreenBeanLotRequest(
                RESTED, new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, code("GOOD"), null, null));

        GreenBeanTraceResponse trace = greenBeanLotService.trace(sorting.goodLotId());

        assertThat(trace.lineage()).extracting(GreenBeanTraceResponse.TracedLot::lotId)
                .containsExactly(sorting.goodLotId(), source.id());
        assertThat(trace.lineage().getFirst().sortedDate()).isEqualTo(RESTED);
        assertThat(trace.origin().sourceType()).isEqualTo("PURCHASE");
        assertThat(trace.origin().processingBatch()).isNull();
        assertThat(trace.origin().purchase().commodity()).isEqualTo(PurchaseCommodity.GREEN_BEAN);
        assertThat(trace.origin().purchase().farmOrigin()).isEqualTo("Aceh Tengah");
    }

    private GreenBeanLotResponse purchasedLot(BigDecimal weightKg) {

        String suffix = UUID.randomUUID().toString();
        Purchase purchase = purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Medan")),
                farmRepository.save(new Farm("Farm " + suffix, "Aceh Tengah")),
                coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix)),
                LocalDate.of(2026, 10, 5),
                new BigDecimal("120000"),
                weightKg,
                PurchaseCommodity.GREEN_BEAN
        ));

        return greenBeanLotService.createFromPurchase(new CreateGreenBeanLotRequest(
                purchase.getId(), code("SRC"), weightKg, ProcessingMethod.NATURAL, HULLED));
    }

    private static String code(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
