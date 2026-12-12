package com.flx.porto.roastflow.costing.model;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanCostInputs;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotCostInput;
import com.flx.porto.roastflow.greenbean.model.dto.SortingCostInput;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchCostInput;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotCostInput;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
import com.flx.porto.roastflow.roasting.model.dto.RoastedLotCostInput;
import com.flx.porto.roastflow.sales.common.SaleLineType;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.PackagingCostInput;
import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// One flow whose numbers can be checked by hand: cherry -> batch -> sorting -> roast -> packaging -> receipt.
class CostCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 1);

    private final UUID cherryPurchase = UUID.randomUUID();
    private final UUID greenPurchase = UUID.randomUUID();
    private final UUID cherryLot = UUID.randomUUID();
    private final UUID batch = UUID.randomUUID();
    private final UUID plainBatch = UUID.randomUUID();
    private final UUID batchLot = UUID.randomUUID();
    private final UUID plainBatchLot = UUID.randomUUID();
    private final UUID purchasedLot = UUID.randomUUID();
    private final UUID sorting = UUID.randomUUID();
    private final UUID goodLot = UUID.randomUUID();
    private final UUID defectLot = UUID.randomUUID();
    private final UUID roastingBatch = UUID.randomUUID();
    private final UUID roastedLot = UUID.randomUUID();
    private final UUID run = UUID.randomUUID();

    private CostCalculator calculator() {
        return new CostCalculator(new CostCalculator.Inputs(
                List.of(new PurchaseCostInput(cherryPurchase, DAY, "Pak Budi", PurchaseCommodity.CHERRY, kg("7000"), kg("100")),
                        new PurchaseCostInput(greenPurchase, DAY, "Importir", PurchaseCommodity.GREEN_BEAN, kg("120000"), kg("30"))),
                List.of(new CherryLotCostInput(cherryLot, "CH-1", cherryPurchase)),
                List.of(new ProcessingBatchCostInput(batch, "PB-1", cherryLot, kg("80"), kg("16"), ProcessingStatus.COMPLETED),
                        new ProcessingBatchCostInput(plainBatch, "PB-2", cherryLot, kg("20"), kg("5"), ProcessingStatus.COMPLETED)),
                new GreenBeanCostInputs(
                        List.of(new GreenBeanLotCostInput(batchLot, "GB-1", GreenBeanGrade.UNSORTED, batch, null, null, kg("16")),
                                new GreenBeanLotCostInput(plainBatchLot, "GB-2", GreenBeanGrade.UNSORTED, plainBatch, null, null, kg("5")),
                                new GreenBeanLotCostInput(purchasedLot, "GB-3", GreenBeanGrade.UNSORTED, null, greenPurchase, null, kg("30")),
                                new GreenBeanLotCostInput(goodLot, "GB-1-G1", GreenBeanGrade.GOOD, null, null, sorting, kg("14")),
                                new GreenBeanLotCostInput(defectLot, "GB-1-D1", GreenBeanGrade.DEFECT, null, null, sorting, kg("2"))),
                        List.of(new SortingCostInput(sorting, batchLot, kg("16"), kg("14")))),
                List.of(new RoastedLotCostInput(roastedLot, roastingBatch, "RB-1", goodLot, kg("1.25"), kg("1.000"))),
                List.of(new PackagingCostInput(run, "PK-1", UUID.randomUUID(), "Natural 250 g", roastedLot, kg("1.040"), 4, kg("3500"))),
                Map.of(batch, kg("100000")),
                Map.of(roastingBatch, kg("15000"))));
    }

    private static BigDecimal kg(String value) {
        return new BigDecimal(value);
    }

    @Test
    void shouldRaiseTheCostPerKgAtEveryLossAlongTheWay() {

        CostCalculator calculator = calculator();

        // (80 kg x 7,000 + 100,000) / 16 kg
        assertThat(calculator.greenBeanCostPerKg(batchLot)).isEqualByComparingTo("41250");
        // 16 kg x 41,250 / 14 kg GOOD: the 2 kg of DEFECT cost nothing and push the cost onto GOOD
        assertThat(calculator.greenBeanCostPerKg(goodLot)).isEqualByComparingTo("47142.857143");
        assertThat(calculator.greenBeanCostPerKg(defectLot)).isEqualByComparingTo("0");
        // (1.25 kg x 47,142.857143 + 15,000 gas) / 1 kg roasted
        assertThat(calculator.roastedCostPerKg(roastedLot)).isEqualByComparingTo("73928.571429");
        // 1.04 kg x 73,928.571429 / 4 pcs + 3,500 pouch
        assertThat(calculator.packagingCostPerPcs(run)).isEqualByComparingTo("22721.428572");
    }

    @Test
    void shouldCostADirectPurchaseAtItsPriceAndABatchWithoutExtrasAtCherryOnly() {

        CostCalculator calculator = calculator();

        assertThat(calculator.greenBeanCostPerKg(purchasedLot)).isEqualByComparingTo("120000");
        // 20 kg x 7,000 / 5 kg, no batch costs entered
        assertThat(calculator.greenBeanCostPerKg(plainBatchLot)).isEqualByComparingTo("28000");
    }

    @Test
    void shouldShareTheDiscountByLineAmountAndCostEachLineFromItsAllocations() {

        UUID sale = UUID.randomUUID();
        List<CostCalculator.LineCost> costs = calculator().costLines(List.of(
                line(sale, 1, SaleLineType.PACKAGED, "2", "170000",
                        new SoldLineCostInput.SoldAllocationCostInput(InventoryLotType.PACKAGED_COFFEE, run, 2, kg("0.500"))),
                line(sale, 2, SaleLineType.GREEN_BEAN_BULK, "1", "150000",
                        new SoldLineCostInput.SoldAllocationCostInput(InventoryLotType.GREEN_BEAN, goodLot, null, kg("1.000")))));

        // Discount 10,000 over a 320,000 subtotal: 170/320 and 150/320 of it.
        assertThat(costs.get(0).revenue()).isEqualByComparingTo("164687.50");
        assertThat(costs.get(1).revenue()).isEqualByComparingTo("145312.50");
        assertThat(costs.get(0).cost()).isEqualByComparingTo("45442.86");
        assertThat(costs.get(1).cost()).isEqualByComparingTo("47142.86");
        assertThat(costs.get(0).profit()).isEqualByComparingTo("119244.64");
    }

    @Test
    void shouldGiveTheRoundingRemainderOfTheDiscountToTheLastLine() {

        UUID sale = UUID.randomUUID();
        List<SoldLineCostInput> lines = List.of(
                discounted(sale, 1, "1"), discounted(sale, 2, "1"), discounted(sale, 3, "1"));

        List<CostCalculator.LineCost> costs = calculator().costLines(lines);

        // 100 off 3 equal lines: 33.33 + 33.33 + 33.34, never a cent lost or invented.
        assertThat(costs).extracting(cost -> lines.getFirst().lineAmount().subtract(cost.revenue()))
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(kg("33.33"), kg("33.33"), kg("33.34"));
    }

    private SoldLineCostInput discounted(UUID sale, int lineNo, String pcs) {
        return new SoldLineCostInput(sale, "INV-2", DAY, SaleStatus.COMPLETED, lineNo, SaleLineType.PACKAGED, UUID.randomUUID(),
                "Natural", kg(pcs), kg("85000"), kg("255000"), kg("100"),
                List.of(new SoldLineCostInput.SoldAllocationCostInput(InventoryLotType.PACKAGED_COFFEE, run, 1, kg("0.250"))));
    }

    private static SoldLineCostInput line(UUID sale, int lineNo, SaleLineType type, String quantity, String amount,
                                          SoldLineCostInput.SoldAllocationCostInput allocation) {
        return new SoldLineCostInput(sale, "INV-1", DAY, SaleStatus.COMPLETED, lineNo, type, UUID.randomUUID(), "line " + lineNo,
                kg(quantity), kg(amount), kg("320000"), kg("10000"), List.of(allocation));
    }
}
