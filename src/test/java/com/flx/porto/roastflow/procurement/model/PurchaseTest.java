package com.flx.porto.roastflow.procurement.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseTest {

    private static Purchase purchaseOf(String pricePerKg, String totalWeightKg) {
        return new Purchase(
                new Supplier("Pak Budi", "081234567890", "Banjarnegara"),
                new Farm("Kebun Budi", "Banjarnegara"),
                new CoffeeVariety("Arabica"),
                LocalDate.of(2026, 10, 1),
                new BigDecimal(pricePerKg),
                new BigDecimal(totalWeightKg)
        );
    }

    @Test
    void shouldAlwaysStoreTotalAmountWithTwoDecimals() {
        assertThat(purchaseOf("35000", "10.500").getTotalAmount()).isEqualTo(new BigDecimal("367500.00"));
    }

    @Test
    void shouldRoundTotalAmountToTwoDecimals() {
        assertThat(purchaseOf("35000.55", "10.123").getTotalAmount()).isEqualTo(new BigDecimal("354310.57"));
    }

    @Test
    void shouldRoundExactHalfUp() {
        // 10.01 x 0.500 = 5.005; HALF_EVEN would give 5.00.
        assertThat(purchaseOf("10.01", "0.500").getTotalAmount()).isEqualTo(new BigDecimal("5.01"));
    }

    @Test
    void shouldRejectTotalAmountThatRoundsToZero() {
        assertThatThrownBy(() -> purchaseOf("0.01", "0.001"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Total amount must be greater than zero after rounding");
    }

    @Test
    void shouldAcceptTotalAmountAtColumnLimit() {
        assertThat(purchaseOf("9999999999999999.99", "1.000").getTotalAmount())
                .isEqualTo(new BigDecimal("9999999999999999.99"));
    }

    @Test
    void shouldRejectTotalAmountBeyondColumnPrecision() {
        assertThatThrownBy(() -> purchaseOf("9999999999999.99", "999999999999.999"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Total amount exceeds the maximum supported value");
    }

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
