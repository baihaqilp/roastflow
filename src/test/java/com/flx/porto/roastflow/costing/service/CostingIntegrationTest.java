package com.flx.porto.roastflow.costing.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.costing.common.CostCategory;
import com.flx.porto.roastflow.costing.common.CostStage;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.CreateCostEntryRequest;
import com.flx.porto.roastflow.costing.model.dto.PurchaseCostingResponse;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleLineRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.service.BulkPriceService;
import com.flx.porto.roastflow.sales.service.PackagingService;
import com.flx.porto.roastflow.sales.service.ProductService;
import com.flx.porto.roastflow.sales.service.SaleService;
import com.flx.porto.roastflow.sales.service.StockFixtures;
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

// The same numbers as CostCalculatorTest's hand calculation, but built through the real services and database.
@SpringBootTest
@Import({TestcontainersConfiguration.class, StockFixtures.class})
class CostingIntegrationTest {

    @Autowired private CostingService costingService;
    @Autowired private RoastingBatchService roastingBatchService;
    @Autowired private PackagingService packagingService;
    @Autowired private ProductService productService;
    @Autowired private SaleService saleService;
    @Autowired private BulkPriceService bulkPriceService;
    @Autowired private StockFixtures stock;
    @Autowired private GreenBeanLotService greenBeanLotService;

    @Test
    void shouldCostAReceiptFromPurchaseToPouchAndFollowCostsEnteredLater() {

        // 10 kg bought at 120,000/kg, sorted into 8 kg GOOD + 2 kg DEFECT: GOOD costs 1,200,000 / 8 = 150,000/kg.
        GreenBeanSortingResponse sorting = stock.sorted("8.000", "2.000");
        RoastingBatchResponse roast = roastingBatchService.create(new CreateRoastingBatchRequest(null, sorting.goodLotId(),
                StockFixtures.ROASTED, new BigDecimal("1.250"), new BigDecimal("1.000"), RoastLevel.MEDIUM, null));
        costingService.addEntry(new CreateCostEntryRequest(CostTargetType.ROASTING_BATCH, roast.id(), CostCategory.ENERGY,
                new BigDecimal("15000"), "Gas"));
        ProductResponse pouch = productService.create(new CreateProductRequest("Cost " + UUID.randomUUID().toString().substring(0, 8),
                250, Grind.BEAN, new BigDecimal("85000"), new BigDecimal("3500")));
        packagingService.create(new CreatePackagingRunRequest(null, pouch.id(), roast.roastedCoffeeLotId(),
                StockFixtures.ROASTED.plusDays(1), 4, new BigDecimal("1.000")));
        SaleResponse sale = saleService.create(new CreateSaleRequest(StockFixtures.ROASTED.plusDays(2),
                List.of(new SaleLineRequest(SaleLineType.PACKAGED, pouch.id(), new BigDecimal("2"))), null, null, PaymentMethod.QRIS, null));

        // Roasted: (1.25 x 150,000 + 15,000) / 1 kg = 202,500/kg; per pouch 1 kg x 202,500 / 4 + 3,500 = 54,125.
        SaleCostingResponse costing = costingService.costSale(sale.id());
        assertThat(costing.revenue()).isEqualByComparingTo("170000");
        assertThat(costing.cost()).isEqualByComparingTo("108250");
        assertThat(costing.profit()).isEqualByComparingTo("61750");
        assertThat(costing.marginPercent()).isEqualByComparingTo("36.32");

        // Labour entered after the sale: roasted becomes 207,500/kg, a pouch 55,375, and the receipt's cost follows.
        costingService.addEntry(new CreateCostEntryRequest(CostTargetType.ROASTING_BATCH, roast.id(), CostCategory.LABOR,
                new BigDecimal("5000"), null));
        assertThat(costingService.costSale(sale.id()).cost()).isEqualByComparingTo("110750");

        LocalDate saleDay = StockFixtures.ROASTED.plusDays(2);
        assertThat(costingService.productReport(saleDay, saleDay).rows())
                .filteredOn(row -> row.sourceId().equals(pouch.id())).singleElement().satisfies(row -> {
                    assertThat(row.quantity()).isEqualByComparingTo("2");
                    assertThat(row.revenue()).isEqualByComparingTo("170000");
                    assertThat(row.cost()).isEqualByComparingTo("110750");
                });
        UUID purchaseId = greenBeanLotService.findById(sorting.sourceLotId()).purchaseId();
        PurchaseCostingResponse detail = costingService.purchaseDetail(purchaseId);
        assertThat(detail.purchase().purchaseAmount()).isEqualByComparingTo("1200000");
        assertThat(detail.purchase().revenue()).isEqualByComparingTo("170000");
        assertThat(detail.purchase().profit()).isEqualByComparingTo("59250");
        assertThat(detail.stages()).filteredOn(stage -> stage.stage() == CostStage.PACKAGING_RUN).singleElement()
                .satisfies(stage -> assertThat(stage.costPerUnit()).isEqualByComparingTo("55375"));
        assertThat(detail.stages()).filteredOn(stage -> "DEFECT".equals(stage.detail())).singleElement()
                .satisfies(stage -> assertThat(stage.costPerUnit()).isEqualByComparingTo("0"));
        assertThat(costingService.purchaseReport()).filteredOn(row -> row.purchaseId().equals(purchaseId)).containsExactly(detail.purchase());

        saleService.cancel(sale.id(), new CancelSaleRequest(StockFixtures.ROASTED.plusDays(2), "Uji"));
        assertThat(costingService.costSale(sale.id()).status()).isEqualTo(SaleStatus.CANCELED);
        assertThat(costingService.productReport(saleDay, saleDay).rows()).noneMatch(row -> row.sourceId().equals(pouch.id()));
        assertThat(costingService.purchaseDetail(purchaseId).purchase().revenue()).isEqualByComparingTo("0");
    }

    @Test
    void shouldCountRejectSalesAsProfitWithNoCostAndCreditTheirPurchase() {

        GreenBeanSortingResponse sorting = stock.sorted("8.000", "2.000");
        bulkPriceService.set(BulkLotType.GREEN_BEAN, sorting.defectLotId(), new BigDecimal("30000"));
        SaleResponse sale = saleService.create(new CreateSaleRequest(StockFixtures.ROASTED.plusDays(3),
                List.of(new SaleLineRequest(SaleLineType.GREEN_BEAN_BULK, sorting.defectLotId(), new BigDecimal("1.000"))),
                null, null, PaymentMethod.CASH, new BigDecimal("30000")));

        // GOOD carries the whole sorting cost, so reject money is pure extra profit (ADR-033).
        SaleCostingResponse costing = costingService.costSale(sale.id());
        assertThat(costing.cost()).isEqualByComparingTo("0");
        assertThat(costing.profit()).isEqualByComparingTo("30000");
        UUID purchaseId = greenBeanLotService.findById(sorting.sourceLotId()).purchaseId();
        assertThat(costingService.purchaseDetail(purchaseId).purchase()).satisfies(purchase -> {
            assertThat(purchase.revenue()).isEqualByComparingTo("30000");
            assertThat(purchase.cost()).isEqualByComparingTo("0");
        });
    }

    @Test
    void shouldRefuseAReversedOrOverlongReportPeriodAndAnUnknownPurchase() {

        LocalDate day = StockFixtures.ROASTED;

        assertThatThrownBy(() -> costingService.productReport(day, day.minusDays(1))).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> costingService.productReport(day, day.plusDays(366))).isInstanceOf(BusinessRuleViolationException.class);
        assertThat(costingService.productReport(day, day.plusDays(365)).from()).isEqualTo(day);
        assertThatThrownBy(() -> costingService.purchaseDetail(UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldListAndRemoveCostEntriesAndRefuseAnUnknownBatch() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        CostEntryResponse gas = costingService.addEntry(new CreateCostEntryRequest(CostTargetType.ROASTING_BATCH, roast.id(),
                CostCategory.ENERGY, new BigDecimal("15000"), "  "));

        assertThat(costingService.findEntries(CostTargetType.ROASTING_BATCH, roast.id()))
                .singleElement().satisfies(entry -> assertThat(entry.notes()).isNull());
        costingService.deleteEntry(gas.id());
        assertThat(costingService.findEntries(CostTargetType.ROASTING_BATCH, roast.id())).isEmpty();
        assertThatThrownBy(() -> costingService.deleteEntry(gas.id())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> costingService.addEntry(new CreateCostEntryRequest(CostTargetType.PROCESSING_BATCH, roast.id(),
                CostCategory.LABOR, BigDecimal.TEN, null))).isInstanceOf(ResourceNotFoundException.class);
    }
}
