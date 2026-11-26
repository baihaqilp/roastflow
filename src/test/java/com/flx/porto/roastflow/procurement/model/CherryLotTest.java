package com.flx.porto.roastflow.procurement.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class CherryLotTest {

    @Test
    void shouldDecreaseRemainingWeight() {

        Purchase purchase = mock(Purchase.class);

        CherryLot cherryLot = new CherryLot(
                purchase,
                "CL-2026-010",
                new BigDecimal("50.000")
        );

        cherryLot.decreaseRemainingWeight(
                new BigDecimal("20.000")
        );

        assertThat(cherryLot.getRemainingWeightKg())
                .isEqualByComparingTo("30.000");
    }

    @Test
    void shouldRejectQuantityGreaterThanRemainingWeight() {

        Purchase purchase = mock(Purchase.class);

        CherryLot cherryLot = new CherryLot(
                purchase,
                "CL-2026-011",
                new BigDecimal("50.000")
        );

        assertThatThrownBy(() ->
                cherryLot.decreaseRemainingWeight(
                        new BigDecimal("60.000")
                ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Quantity exceeds remaining cherry lot weight");
    }

    @Test
    void shouldRejectZeroQuantity() {

        Purchase purchase = mock(Purchase.class);

        CherryLot cherryLot = new CherryLot(
                purchase,
                "CL-2026-012",
                new BigDecimal("50.000")
        );

        assertThatThrownBy(() ->
                cherryLot.decreaseRemainingWeight(
                        BigDecimal.ZERO
                ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Quantity must be greater than zero");
    }
}