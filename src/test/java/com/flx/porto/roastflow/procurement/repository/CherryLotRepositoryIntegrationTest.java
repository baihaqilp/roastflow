package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class CherryLotRepositoryIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private CherryLotRepository cherryLotRepository;

    @Autowired
    private PurchaseRepository purchaseRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private CoffeeVarietyRepository coffeeVarietyRepository;

    @Test
    void shouldSaveAndFindCherryLot() {

        Supplier supplier =
                supplierRepository.save(
                        new Supplier(
                "Pak Budi",
                "081234567890",
                "Banjarnegara, Jawa Tengah"
        )
                );

        Farm farm =
                farmRepository.save(
                        new Farm(
                                "Kebun Budi",
                                "Banjarnegara"
                        )
                );

        CoffeeVariety variety =
                coffeeVarietyRepository.save(
                        new CoffeeVariety("Arabica")
                );

        Purchase purchase =
                purchaseRepository.save(
                        new Purchase(
                                supplier,
                                farm,
                                variety,
                                LocalDate.of(2026, 10, 1),
                                new BigDecimal("35000"),
                                new BigDecimal("50.000")
                        )
                );

        CherryLot lot =
                new CherryLot(
                        purchase,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        CherryLot saved =
                cherryLotRepository.save(lot);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getLotCode())
                .isEqualTo("CH-2026-001");

        assertThat(saved.getInitialWeightKg())
                .isEqualByComparingTo("20.000");

        assertThat(saved.getRemainingWeightKg())
                .isEqualByComparingTo("20.000");

        assertThat(saved.getStatus())
                .isEqualTo(CherryLotStatus.AVAILABLE);

        assertThat(saved.getPurchase().getId())
                .isEqualTo(purchase.getId());
    }

    @Test
    void shouldPersistDepletedStatusAsEnumName() {

        Purchase purchase = purchaseRepository.save(new Purchase(
                supplierRepository.save(new Supplier("Pak Budi", "081234567890", "Banjarnegara")),
                farmRepository.save(new Farm("Kebun Budi", "Banjarnegara")),
                coffeeVarietyRepository.save(new CoffeeVariety("Arabica")),
                LocalDate.of(2026, 10, 1),
                new BigDecimal("35000"),
                new BigDecimal("20.000")
        ));
        CherryLot lot = cherryLotRepository.save(new CherryLot(purchase, "CH-2026-DEP", new BigDecimal("20.000")));

        lot.decreaseRemainingWeight(new BigDecimal("20.000"));
        entityManager.flush();
        entityManager.clear();

        // Stored as VARCHAR(20); renaming a constant would orphan existing rows.
        Object storedStatus = entityManager
                .createNativeQuery("select status from cherry_lots where id = :id")
                .setParameter("id", lot.getId())
                .getSingleResult();

        assertThat(storedStatus).isEqualTo("DEPLETED");
        assertThat(cherryLotRepository.findById(lot.getId()).orElseThrow().getStatus())
                .isEqualTo(CherryLotStatus.DEPLETED);
    }

    @Test
    void shouldDetectDuplicateLotCode() {

        Supplier supplier =
                supplierRepository.save(
                        new Supplier(
                "Pak Budi",
                "081234567890",
                "Banjarnegara, Jawa Tengah"
        )
                );

        Farm farm =
                farmRepository.save(
                        new Farm(
                                "Kebun Budi",
                                "Banjarnegara"
                        )
                );

        CoffeeVariety variety =
                coffeeVarietyRepository.save(
                        new CoffeeVariety("Arabica")
                );

        Purchase purchase =
                purchaseRepository.save(
                        new Purchase(
                                supplier,
                                farm,
                                variety,
                                LocalDate.of(2026, 10, 1),
                                new BigDecimal("35000"),
                                new BigDecimal("50.000")
                        )
                );

        cherryLotRepository.save(
                new CherryLot(
                        purchase,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                )
        );

        assertThat(
                cherryLotRepository
                        .existsByLotCodeIgnoreCase("CH-2026-001")
        ).isTrue();
    }
}