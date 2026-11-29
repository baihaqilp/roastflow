package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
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
import java.util.List;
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

    @Test
    void shouldListPurchasesWithSupplierFarmAndVarietyInOneQuery() {

        List<String> supplierNames = List.of(createPurchase(), createPurchase(), createPurchase());
        statistics.clear();

        List<PurchaseResponse> purchases = purchaseService.findAll();

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        assertThat(purchases).extracting(PurchaseResponse::supplierName).containsAll(supplierNames);
        assertThat(purchases).allSatisfy(purchase -> {
            assertThat(purchase.farmName()).isNotBlank();
            assertThat(purchase.varietyName()).isNotBlank();
        });
    }

    private String createPurchase() {
        String suffix = UUID.randomUUID().toString();
        Supplier supplier = supplierRepository.save(new Supplier("Supplier " + suffix, "081234567890", "Banjarnegara"));
        Farm farm = farmRepository.save(new Farm("Farm " + suffix, "Banjarnegara"));
        CoffeeVariety variety = coffeeVarietyRepository.save(new CoffeeVariety("Variety " + suffix));
        purchaseRepository.save(new Purchase(supplier, farm, variety, LocalDate.of(2026, 10, 5),
                new BigDecimal("30000"), new BigDecimal("10.000")));
        return supplier.getName();
    }
}
