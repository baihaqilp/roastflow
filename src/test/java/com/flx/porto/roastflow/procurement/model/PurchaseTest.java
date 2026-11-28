package com.flx.porto.roastflow.procurement.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseTest {

    private final Purchase purchase = new Purchase(
            new Supplier("Pak Budi", "081234567890", "Banjarnegara"),
            new Farm("Kebun Budi", "Banjarnegara"),
            new CoffeeVariety("Arabica"),
            LocalDate.of(2026, 10, 1),
            new BigDecimal("35000"),
            new BigDecimal("25.000")
    );

    @Test
    void shouldAllowFirstLotUsingWholePurchaseWeight() {
        assertThatCode(() -> purchase.ensureCanAllocate(BigDecimal.ZERO, new BigDecimal("25.000")))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldAllowLotThatExactlyUsesRemainingPurchaseWeight() {
        assertThatCode(() -> purchase.ensureCanAllocate(new BigDecimal("20.000"), new BigDecimal("5.000")))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectLotThatExceedsRemainingPurchaseWeightByOneGram() {
        assertThatThrownBy(() -> purchase.ensureCanAllocate(new BigDecimal("20.000"), new BigDecimal("5.001")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cherry lot weight 5.001 kg exceeds unallocated purchase weight 5 kg");
    }

    @Test
    void shouldRejectAnyLotWhenPurchaseIsFullyAllocated() {
        assertThatThrownBy(() -> purchase.ensureCanAllocate(new BigDecimal("25.000"), new BigDecimal("0.001")))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cherry lot weight 0.001 kg exceeds unallocated purchase weight 0 kg");
    }
}
