package com.flx.porto.roastflow.inventory.service;

import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class StockAdjustmentTest {

    @Test
    void shouldAdjustOutWhenScaleShowsLessThanRecords() {
        assertThat(StockAdjustment.typeFor(new BigDecimal("10.000"), new BigDecimal("9.600")))
                .contains(InventoryTransactionType.ADJUSTMENT_OUT);
    }

    @Test
    void shouldAdjustInWhenScaleShowsMoreThanRecords() {
        assertThat(StockAdjustment.typeFor(new BigDecimal("9.600"), new BigDecimal("10.000")))
                .contains(InventoryTransactionType.ADJUSTMENT_IN);
    }

    @Test
    void shouldNotAdjustWhenWeightsMatchRegardlessOfScale() {
        assertThat(StockAdjustment.typeFor(new BigDecimal("10.000"), new BigDecimal("10"))).isEmpty();
    }
}
