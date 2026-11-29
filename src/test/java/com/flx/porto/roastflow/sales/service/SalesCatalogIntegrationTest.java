package com.flx.porto.roastflow.sales.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateProductRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({TestcontainersConfiguration.class, StockFixtures.class})
class SalesCatalogIntegrationTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private BulkPriceService bulkPriceService;

    @Autowired
    private StockFixtures stock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldCreateAndRepriceAProductButRefuseADuplicateName() {

        String name = "Natural " + UUID.randomUUID().toString().substring(0, 8);
        ProductResponse created = productService.create(new CreateProductRequest(" " + name + " ", 250, Grind.BEAN, new BigDecimal("85000")));

        ProductResponse updated = productService.update(created.id(), new UpdateProductRequest(new BigDecimal("90000.50"), false));

        assertThat(created.name()).isEqualTo(name);
        assertThat(updated.price()).isEqualByComparingTo("90000.50");
        assertThat(updated.active()).isFalse();
        assertThat(updated.netWeightG()).isEqualTo(250);
        assertThatThrownBy(() -> productService.create(new CreateProductRequest(name.toUpperCase(), 100, Grind.GROUND, BigDecimal.TEN)))
                .isInstanceOf(DuplicateResourceException.class);
        // The index also stops a second writer that slipped past the service check.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO products (name, net_weight_g, grind, price) VALUES (?, 100, 'BEAN', 10)", name.toLowerCase()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(productService.findAll(new PageQuery(0, 100)).content()).extracting(ProductResponse::id).contains(created.id());
    }

    @Test
    void shouldPriceAGoodGreenBeanLotAndChangeThePriceInPlace() {

        GreenBeanSortingResponse sorting = stock.sorted("8.000", "2.000");

        bulkPriceService.set(BulkLotType.GREEN_BEAN, sorting.goodLotId(), new BigDecimal("150000"));
        var changed = bulkPriceService.set(BulkLotType.GREEN_BEAN, sorting.goodLotId(), new BigDecimal("155000"));

        assertThat(changed.pricePerKg()).isEqualByComparingTo("155000");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM bulk_prices WHERE green_bean_lot_id = ?", Integer.class,
                sorting.goodLotId())).isEqualTo(1);
    }

    @Test
    void shouldRefuseToPriceDefectOrUnsortedGreenBean() {

        GreenBeanSortingResponse sorting = stock.sorted("8.000", "2.000");

        assertThatThrownBy(() -> bulkPriceService.set(BulkLotType.GREEN_BEAN, sorting.defectLotId(), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Only GOOD");
        assertThatThrownBy(() -> bulkPriceService.set(BulkLotType.GREEN_BEAN, stock.unsortedLot("5.000").id(), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("UNSORTED");
    }

    @Test
    void shouldPriceARoastedLotButNotOneWithoutStock() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");

        assertThat(bulkPriceService.set(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId(), new BigDecimal("320000")).lotId())
                .isEqualTo(roast.roastedCoffeeLotId());

        // Roasting the whole GOOD lot leaves it empty, so it can no longer be priced for sale.
        assertThatThrownBy(() -> bulkPriceService.set(BulkLotType.GREEN_BEAN, roast.greenBeanLotId(), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("no stock left");
    }

    @Test
    void shouldRemoveAPriceAndReportAMissingOne() {

        RoastingBatchResponse roast = stock.roasted("1.250", "1.000");
        bulkPriceService.set(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId(), new BigDecimal("320000"));

        bulkPriceService.remove(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId());

        assertThatThrownBy(() -> bulkPriceService.remove(BulkLotType.ROASTED_COFFEE, roast.roastedCoffeeLotId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> bulkPriceService.set(BulkLotType.ROASTED_COFFEE, UUID.randomUUID(), BigDecimal.TEN))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldLetTheDatabaseRejectAPriceForTwoLotsOrNone() {

        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO bulk_prices (price_per_kg) VALUES (10)"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO users (username, password_hash, role) VALUES ('x', 'y', 'BARISTA')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
