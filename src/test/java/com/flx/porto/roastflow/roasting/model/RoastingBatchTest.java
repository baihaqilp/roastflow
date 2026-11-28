package com.flx.porto.roastflow.roasting.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.common.RoastedCoffeeLotStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class RoastingBatchTest {

    private static RoastingBatch roast(String inputKg, String outputKg) {
        return new RoastingBatch("RB-2026-001", mock(GreenBeanLot.class), LocalDate.of(2026, 11, 1),
                new BigDecimal(inputKg), new BigDecimal(outputKg), RoastLevel.MEDIUM, "Drop at 205 C");
    }

    @Test
    void shouldComputeActualRoastLossFromMeasuredWeights() {

        RoastingBatch batch = roast("1.250", "1.010");

        assertThat(batch.getRoastLossKg()).isEqualByComparingTo("0.240");
        assertThat(batch.getRoastLossPercent()).isEqualTo(new BigDecimal("19.20"));
    }

    @Test
    void shouldRoundLossPercentHalfUp() {
        // 1/3 kg loss on 3 kg = 33.333...%.
        assertThat(roast("3.000", "2.000").getRoastLossPercent()).isEqualTo(new BigDecimal("33.33"));
    }

    @Test
    void shouldRejectOutputEqualToInput() {

        assertThatThrownBy(() -> roast("1.000", "1.000"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Roasted output weight must be lower than the green bean input weight");
    }

    @Test
    void shouldCreateRoastedLotWithTheMeasuredOutput() {

        RoastedCoffeeLot roastedLot = new RoastedCoffeeLot(roast("2.000", "1.620"));

        assertThat(roastedLot.getInitialWeightKg()).isEqualByComparingTo("1.620");
        assertThat(roastedLot.getRemainingWeightKg()).isEqualByComparingTo("1.620");
        assertThat(roastedLot.getStatus()).isEqualTo(RoastedCoffeeLotStatus.AVAILABLE);
    }
}
