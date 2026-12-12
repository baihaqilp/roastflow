package com.flx.porto.roastflow.greenbean.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GreenBeanSortingTest {

    private static final LocalDate HULLED = LocalDate.of(2026, 10, 1);
    private static final LocalDate RESTED = HULLED.plusDays(GreenBeanLot.MIN_RESTING_DAYS);

    private static GreenBeanLot unsortedLot() {
        Purchase purchase = new Purchase(
                new Supplier("Importir Kopi", "081234567890", "Medan"),
                new Farm("Kebun Gayo", "Aceh Tengah"),
                new CoffeeVariety("Gayo 1"),
                LocalDate.of(2026, 10, 5),
                new BigDecimal("120000"),
                new BigDecimal("30.000"),
                PurchaseCommodity.GREEN_BEAN
        );
        return new GreenBeanLot(purchase, "GB-SRC", new BigDecimal("30.000"), ProcessingMethod.HONEY, HULLED);
    }

    @Test
    void shouldSortPartOfRestedLotAndReportUnaccountedWeight() {

        GreenBeanLot lot = unsortedLot();

        GreenBeanSorting sorting = lot.sort(RESTED, new BigDecimal("20.000"),
                new BigDecimal("15.500"), new BigDecimal("4.000"), "Hand sorted");

        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("10.000");
        assertThat(lot.getStatus()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
        assertThat(sorting.getUnaccountedWeightKg()).isEqualByComparingTo("0.500");
    }

    @Test
    void shouldRejectSortingBeforeRestingEnds() {

        assertThatThrownBy(() -> unsortedLot().sort(RESTED.minusDays(1), new BigDecimal("10.000"),
                new BigDecimal("9.000"), BigDecimal.ZERO, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Lot is still resting until 2026-10-15");
    }

    @Test
    void shouldRejectOutputsHeavierThanSortedInput() {

        assertThatThrownBy(() -> unsortedLot().sort(RESTED, new BigDecimal("10.000"),
                new BigDecimal("8.000"), new BigDecimal("2.001"), null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("GOOD + DEFECT weight cannot exceed sorted input weight");
    }

    @Test
    void shouldRejectSortingWithoutAnyOutput() {

        assertThatThrownBy(() -> unsortedLot().sort(RESTED, new BigDecimal("10.000"),
                BigDecimal.ZERO, BigDecimal.ZERO, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Sorting must produce GOOD or DEFECT weight");
    }

    @Test
    void shouldRejectSortingMoreThanRemains() {

        assertThatThrownBy(() -> unsortedLot().sort(RESTED, new BigDecimal("30.001"),
                new BigDecimal("30.000"), BigDecimal.ZERO, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Quantity exceeds remaining green bean lot weight");
    }

    @Test
    void shouldGiveSortedLotsTheSourceMethodAndResting() {

        GreenBeanLot source = unsortedLot();
        GreenBeanSorting sorting = source.sort(RESTED, new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, null);

        GreenBeanLot good = new GreenBeanLot(sorting, "GB-GOOD", new BigDecimal("9.000"), GreenBeanGrade.GOOD);

        assertThat(good.getGrade()).isEqualTo(GreenBeanGrade.GOOD);
        assertThat(good.getProcessingMethod()).isEqualTo(ProcessingMethod.HONEY);
        assertThat(good.getRestingEndDate()).isEqualTo(RESTED);
        assertThat(good.isReadyForRoasting(RESTED)).isTrue();
    }

    @Test
    void shouldNotSortAnAlreadySortedLot() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, null);
        GreenBeanLot good = new GreenBeanLot(sorting, "GB-GOOD", new BigDecimal("9.000"), GreenBeanGrade.GOOD);

        assertThatThrownBy(() -> good.sort(RESTED, new BigDecimal("1.000"), new BigDecimal("1.000"), BigDecimal.ZERO, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only unsorted lots can be sorted");
    }

    @Test
    void shouldDisposeDefectLotUntilDepleted() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null);
        GreenBeanLot defect = new GreenBeanLot(sorting, "GB-DEF", new BigDecimal("3.000"), GreenBeanGrade.DEFECT);

        defect.dispose(DispositionType.GIVEN_AWAY, RESTED, new BigDecimal("2.000"), "Neighbours");
        defect.dispose(DispositionType.SOLD, RESTED.plusDays(3), new BigDecimal("1.000"), null);

        assertThat(defect.getRemainingWeightKg()).isEqualByComparingTo("0");
        assertThat(defect.getStatus()).isEqualTo(GreenBeanLotStatus.DEPLETED);
    }

    @Test
    void shouldOnlyDisposeDefectLots() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, null);
        GreenBeanLot good = new GreenBeanLot(sorting, "GB-GOOD", new BigDecimal("9.000"), GreenBeanGrade.GOOD);

        assertThatThrownBy(() -> good.dispose(DispositionType.SOLD, RESTED, new BigDecimal("1.000"), null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only DEFECT lots can be given away or sold here");
    }

    @Test
    void shouldRejectDispositionBeforeSortingDate() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null);
        GreenBeanLot defect = new GreenBeanLot(sorting, "GB-DEF", new BigDecimal("3.000"), GreenBeanGrade.DEFECT);

        assertThatThrownBy(() -> defect.dispose(DispositionType.GIVEN_AWAY, RESTED.minusDays(1), new BigDecimal("1.000"), null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Disposition date cannot be before the sorting date 2026-10-15");
    }

    @Test
    void shouldConsumeGoodLotForRoasting() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, null);
        GreenBeanLot good = new GreenBeanLot(sorting, "GB-GOOD", new BigDecimal("9.000"), GreenBeanGrade.GOOD);

        good.consumeForRoasting(new BigDecimal("1.250"), RESTED.plusDays(1));

        assertThat(good.getRemainingWeightKg()).isEqualByComparingTo("7.750");
    }

    @Test
    void shouldRefuseToRoastUnsortedLot() {

        assertThatThrownBy(() -> unsortedLot().consumeForRoasting(new BigDecimal("1.000"), RESTED))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only GOOD lots can be roasted; sort the lot first");
    }

    @Test
    void shouldRefuseToRoastDefectLot() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null);
        GreenBeanLot defect = new GreenBeanLot(sorting, "GB-DEF", new BigDecimal("3.000"), GreenBeanGrade.DEFECT);

        assertThatThrownBy(() -> defect.consumeForRoasting(new BigDecimal("1.000"), RESTED))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only GOOD lots can be roasted; sort the lot first");
    }

    @Test
    void shouldSellDefectAsRejectAndAlsoDisposeOfTheRestOfTheSameLot() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null);
        GreenBeanLot defect = new GreenBeanLot(sorting, "GB-DEF", new BigDecimal("3.000"), GreenBeanGrade.DEFECT);

        defect.consumeForSale(new BigDecimal("2.000"), RESTED);
        defect.dispose(DispositionType.GIVEN_AWAY, RESTED, new BigDecimal("1.000"), null);

        assertThat(defect.getRemainingWeightKg()).isEqualByComparingTo("0");
        assertThat(defect.getStatus()).isEqualTo(GreenBeanLotStatus.DEPLETED);
    }

    @Test
    void shouldRefuseToSellAnUnsortedLotOrBeforeTheSortingDate() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED, new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null);
        GreenBeanLot defect = new GreenBeanLot(sorting, "GB-DEF", new BigDecimal("3.000"), GreenBeanGrade.DEFECT);

        assertThatThrownBy(() -> unsortedLot().consumeForSale(new BigDecimal("1.000"), RESTED))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Only sorted green bean lots can be sold; lot GB-SRC is UNSORTED");
        assertThatThrownBy(() -> defect.consumeForSale(new BigDecimal("1.000"), RESTED.minusDays(1)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Sale date cannot be before 2026-10-15");
    }

    @Test
    void shouldRefuseRoastDateBeforeSorting() {

        GreenBeanSorting sorting = unsortedLot().sort(RESTED.plusDays(5), new BigDecimal("10.000"), new BigDecimal("9.000"), BigDecimal.ZERO, null);
        GreenBeanLot good = new GreenBeanLot(sorting, "GB-GOOD", new BigDecimal("9.000"), GreenBeanGrade.GOOD);

        assertThatThrownBy(() -> good.consumeForRoasting(new BigDecimal("1.000"), RESTED.plusDays(4)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Roast date cannot be before the sorting date 2026-10-20");
    }
}
