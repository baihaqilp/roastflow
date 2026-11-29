package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class PurchaseQueryCountIntegrationTest {

    @Autowired
    private PurchaseService purchaseService;

    @Autowired
    private PurchaseRepository purchaseRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private CoffeeVarietyRepository coffeeVarietyRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    // Toggled at runtime rather than via a property, so this test shares the cached context and container.
    @BeforeEach
    void enableStatistics() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
    }

    @AfterEach
    void disableStatistics() {
        statistics.setStatisticsEnabled(false);
    }

    // Equal statement counts for a 1-row and a 3-row page mean no query runs per row (no N+1).
    @Test
    void shouldListPurchasesWithoutExtraQueriesPerRow() {

        createPurchase();
        createPurchase();
        createPurchase();

        long oneRow = statementsFor(() -> purchaseService.findAll(new PageQuery(0, 1)));
        long threeRows = statementsFor(() -> purchaseService.findAll(new PageQuery(0, 3)));

        assertThat(threeRows).isEqualTo(oneRow);
        assertThat(oneRow).as("page select + count").isEqualTo(2);
        assertThat(purchaseService.findAll(new PageQuery(0, 3)).content()).hasSize(3).allSatisfy(purchase -> {
            assertThat(purchase.supplierName()).isNotBlank();
            assertThat(purchase.farmName()).isNotBlank();
            assertThat(purchase.varietyName()).isNotBlank();
        });
    }

    private long statementsFor(Runnable call) {
        statistics.clear();
        call.run();
        return statistics.getPrepareStatementCount();
    }

    private void createPurchase() {
        String suffix = UUID.randomUUID().toString();
        Supplier supplier = supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara"));
        Farm farm = farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara"));
        CoffeeVariety variety = coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix));
        purchaseRepository.save(new Purchase(supplier, farm, variety, LocalDate.of(2026, 10, 5),
                new BigDecimal("30000"), new BigDecimal("10.000")));
    }
}
