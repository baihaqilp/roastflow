package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.common.Grind;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackagingRunTest {

    private static final Product POUCH = new Product("Natural 250 g", 250, Grind.GROUND, new BigDecimal("85000"));

    @Test
    void shouldReportTheNetWeightPackedAndTheLossFromGrinding() {

        PackagingRun run = new PackagingRun("PK-1", POUCH, UUID.randomUUID(), LocalDate.of(2026, 10, 21), 8, new BigDecimal("2.080"));

        assertThat(run.getPackedWeightKg()).isEqualByComparingTo("2.000");
        assertThat(run.getPackagingLossKg()).isEqualByComparingTo("0.080");
        assertThat(run.getRemainingPcs()).isEqualTo(8);
        assertThat(run.getRemainingWeightKg()).isEqualByComparingTo("2.000");
    }

    @Test
    void shouldAcceptExactlyTheNetWeightButNotLess() {

        assertThat(new PackagingRun("PK-2", POUCH, UUID.randomUUID(), LocalDate.of(2026, 10, 21), 3, new BigDecimal("0.750"))
                .getPackagingLossKg()).isEqualByComparingTo("0");

        assertThatThrownBy(() -> new PackagingRun("PK-3", POUCH, UUID.randomUUID(), LocalDate.of(2026, 10, 21), 3, new BigDecimal("0.749")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Roasted coffee used (0.749 kg) is less than 3 x 250 g = 0.75 kg");
        assertThatThrownBy(() -> new PackagingRun("PK-4", POUCH, UUID.randomUUID(), LocalDate.of(2026, 10, 21), 0, BigDecimal.ONE))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldConvertOddGramWeightsExactly() {

        Product sample = new Product("Sample 33 g", 33, Grind.BEAN, BigDecimal.TEN);

        assertThat(PackagingRun.packedWeightOf(sample, 7)).isEqualByComparingTo("0.231");
    }
}
