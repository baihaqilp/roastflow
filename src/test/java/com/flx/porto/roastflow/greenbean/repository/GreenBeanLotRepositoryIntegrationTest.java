package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class GreenBeanLotRepositoryIntegrationTest {

    private static final LocalDate HULLING_DATE = LocalDate.of(2026, 9, 3);

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private GreenBeanLotRepository greenBeanLotRepository;

    @Autowired
    private ProcessingBatchRepository processingBatchRepository;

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

    private CherryLot cherryLot;

    @BeforeEach
    void setUp() {

        Supplier supplier = supplierRepository.save(
                new Supplier("Pak Budi", "081234567890", "Banjarnegara, Jawa Tengah")
        );

        Farm farm = farmRepository.save(
                new Farm("Kebun Budi", "Banjarnegara Jawa Tengah")
        );

        CoffeeVariety variety = coffeeVarietyRepository.save(
                new CoffeeVariety("Arabica")
        );

        Purchase purchase = purchaseRepository.save(
                new Purchase(
                        supplier,
                        farm,
                        variety,
                        LocalDate.of(2026, 8, 1),
                        new BigDecimal("50000.00"),
                        new BigDecimal("50.000")
                )
        );

        cherryLot = cherryLotRepository.save(
                new CherryLot(purchase, "CL-2026-001", new BigDecimal("50.000"))
        );
    }

    private ProcessingBatch saveCompletedBatch(String batchCode) {

        ProcessingBatch batch = new ProcessingBatch(
                cherryLot,
                batchCode,
                ProcessingMethod.NATURAL,
                new BigDecimal("20.000"),
                LocalDate.of(2026, 8, 1)
        );

        batch.startProcessing();
        batch.getProcessingMethod().stepsBeforeDrying()
                .forEach(step -> batch.recordStep(step, batch.getStartDate(), null, null, null));
        batch.startDrying(LocalDate.of(2026, 8, 10));
        batch.complete(LocalDate.of(2026, 9, 1), new BigDecimal("4.000"));

        return processingBatchRepository.save(batch);
    }

    @Test
    void shouldSaveAndFindGreenBeanLot() {

        ProcessingBatch batch = saveCompletedBatch("PB-2026-001");

        GreenBeanLot saved = greenBeanLotRepository.saveAndFlush(
                new GreenBeanLot(batch, "GB-2026-0001", HULLING_DATE)
        );

        // Without clear(), findById returns the cached instance instead of reading the row back.
        entityManager.clear();

        GreenBeanLot found = greenBeanLotRepository.findById(saved.getId())
                .orElseThrow();

        assertThat(found.getLotCode()).isEqualTo("GB-2026-0001");
        assertThat(found.getProcessingBatch().getId()).isEqualTo(batch.getId());
        assertThat(found.getInitialWeightKg()).isEqualByComparingTo("4.000");
        assertThat(found.getRemainingWeightKg()).isEqualByComparingTo("4.000");
        assertThat(found.getHullingDate()).isEqualTo(HULLING_DATE);
        assertThat(found.getStatus()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldFindByLotCodeIgnoringCase() {

        greenBeanLotRepository.save(
                new GreenBeanLot(saveCompletedBatch("PB-2026-002"), "GB-2026-0002", HULLING_DATE)
        );

        assertThat(greenBeanLotRepository.existsByLotCodeIgnoreCase("gb-2026-0002"))
                .isTrue();
        assertThat(greenBeanLotRepository.existsByLotCodeIgnoreCase("GB-NOT-EXIST"))
                .isFalse();
    }

    @Test
    void shouldReportWhetherProcessingBatchAlreadyHasLot() {

        ProcessingBatch batchWithLot = saveCompletedBatch("PB-2026-003");
        ProcessingBatch batchWithoutLot = saveCompletedBatch("PB-2026-004");

        greenBeanLotRepository.save(
                new GreenBeanLot(batchWithLot, "GB-2026-0003", HULLING_DATE)
        );

        assertThat(greenBeanLotRepository.existsByProcessingBatchId(batchWithLot.getId()))
                .isTrue();
        assertThat(greenBeanLotRepository.existsByProcessingBatchId(batchWithoutLot.getId()))
                .isFalse();
        assertThat(greenBeanLotRepository.existsByProcessingBatchId(UUID.randomUUID()))
                .isFalse();
    }

    @Test
    void shouldRejectSecondLotForSameProcessingBatch() {

        ProcessingBatch batch = saveCompletedBatch("PB-2026-005");

        greenBeanLotRepository.saveAndFlush(
                new GreenBeanLot(batch, "GB-2026-0005", HULLING_DATE)
        );

        GreenBeanLot secondLot = new GreenBeanLot(batch, "GB-2026-0006", HULLING_DATE);

        assertThatThrownBy(() -> greenBeanLotRepository.saveAndFlush(secondLot))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_green_bean_lots_processing_batch_id");
    }

    @Test
    void shouldRejectDuplicateLotCode() {

        greenBeanLotRepository.saveAndFlush(
                new GreenBeanLot(saveCompletedBatch("PB-2026-007"), "GB-2026-0007", HULLING_DATE)
        );

        GreenBeanLot duplicate =
                new GreenBeanLot(saveCompletedBatch("PB-2026-008"), "GB-2026-0007", HULLING_DATE);

        assertThatThrownBy(() -> greenBeanLotRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_green_bean_lots_lot_code");
    }

    @Test
    void shouldRejectGreenBeanLotWithoutAnySource() {

        // Neither a processing batch nor a purchase: only chk_green_bean_lots_single_source can stop it.
        assertThatThrownBy(() -> entityManager.createNativeQuery("""
                        insert into green_bean_lots (lot_code, initial_weight_kg, remaining_weight_kg, processing_method, status)
                        values ('GB-ORPHAN', 1, 1, 'NATURAL', 'AVAILABLE')""")
                .executeUpdate())
                .isInstanceOf(PersistenceException.class)
                .hasStackTraceContaining("chk_green_bean_lots_single_source");
    }

    @Test
    void shouldRejectSortingWhoseOutputsExceedItsInput() {

        GreenBeanLot lot = greenBeanLotRepository.saveAndFlush(new GreenBeanLot(saveCompletedBatch("PB-2026-RECON"), "GB-2026-RECON", LocalDate.of(2026, 9, 3)));

        assertThatThrownBy(() -> entityManager.createNativeQuery("""
                        insert into green_bean_sortings (source_lot_id, sorted_date, input_weight_kg, good_weight_kg, defect_weight_kg)
                        values (:id, date '2026-10-01', 1, 0.8, 0.3)""")
                .setParameter("id", lot.getId())
                .executeUpdate())
                .isInstanceOf(PersistenceException.class)
                .hasStackTraceContaining("chk_green_bean_sortings_reconciliation");
    }
}
