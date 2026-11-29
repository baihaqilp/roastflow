package com.flx.porto.roastflow.sales.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    @Test
    void shouldRefuseAZeroWeightOrAFreePrice() {

        assertThatThrownBy(() -> new Product("Natural", 0, Grind.BEAN, BigDecimal.TEN))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> new Product("Natural", 250, Grind.BEAN, BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleViolationException.class);

        Product product = new Product("Natural", 250, Grind.BEAN, BigDecimal.TEN);
        assertThatThrownBy(() -> product.update(new BigDecimal("-1"), true)).isInstanceOf(BusinessRuleViolationException.class);
        assertThat(product.getPrice()).isEqualByComparingTo("10");
    }

    @Test
    void shouldKeepABulkPriceOnExactlyTheLotItWasSetFor() {

        UUID lotId = UUID.randomUUID();
        BulkPrice price = new BulkPrice(BulkLotType.ROASTED_COFFEE, lotId, new BigDecimal("320000"));

        assertThat(price.getLotType()).isEqualTo(BulkLotType.ROASTED_COFFEE);
        assertThat(price.getLotId()).isEqualTo(lotId);
        assertThatThrownBy(() -> price.changePrice(BigDecimal.ZERO)).isInstanceOf(BusinessRuleViolationException.class);
    }
}
