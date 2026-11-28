package com.flx.porto.roastflow;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Native inserts bypass the service pre-checks, so only the V9 indexes can reject these rows.
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class CaseInsensitiveUniqueIndexIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldRejectSupplierNameDifferingOnlyInCase() {
        insert("insert into suppliers (name) values ('Pak Budi')");

        assertRejectedBy("uk_suppliers_name_ci", "insert into suppliers (name) values ('PAK BUDI')");
    }

    @Test
    void shouldRejectFarmNameDifferingOnlyInCase() {
        insert("insert into farms (name, origin) values ('Kebun Budi', 'Banjarnegara')");

        assertRejectedBy("uk_farms_name_ci", "insert into farms (name, origin) values ('kebun budi', 'Dieng')");
    }

    @Test
    void shouldRejectCoffeeVarietyNameDifferingOnlyInCase() {
        insert("insert into coffee_varieties (name) values ('Sigarar Utang')");

        assertRejectedBy("uk_coffee_varieties_name_ci", "insert into coffee_varieties (name) values ('sigarar utang')");
    }

    @Test
    void shouldRejectCherryLotCodeDifferingOnlyInCase() {
        UUID purchaseId = insertPurchase();
        insert(cherryLotSql(purchaseId, "CH-2026-001"));

        assertRejectedBy("uk_cherry_lots_lot_code_ci", cherryLotSql(purchaseId, "ch-2026-001"));
    }

    @Test
    void shouldRejectProcessingBatchCodeDifferingOnlyInCase() {
        UUID cherryLotId = insertReturningId(cherryLotSql(insertPurchase(), "CH-2026-002") + " returning id");
        insert(batchSql(cherryLotId, "PB-2026-001"));

        assertRejectedBy("uk_processing_batches_batch_code_ci", batchSql(cherryLotId, "pb-2026-001"));
    }

    @Test
    void shouldRejectGreenBeanLotCodeDifferingOnlyInCase() {
        UUID cherryLotId = insertReturningId(cherryLotSql(insertPurchase(), "CH-2026-003") + " returning id");
        UUID firstBatchId = insertReturningId(batchSql(cherryLotId, "PB-2026-002") + " returning id");
        UUID secondBatchId = insertReturningId(batchSql(cherryLotId, "PB-2026-003") + " returning id");
        insert(greenBeanLotSql(firstBatchId, "GB-2026-0001"));

        assertRejectedBy("uk_green_bean_lots_lot_code_ci", greenBeanLotSql(secondBatchId, "gb-2026-0001"));
    }

    private UUID insertPurchase() {
        String suffix = UUID.randomUUID().toString();
        UUID supplierId = insertReturningId("insert into suppliers (name) values ('S " + suffix + "') returning id");
        UUID farmId = insertReturningId(
                "insert into farms (name, origin) values ('F " + suffix + "', 'Banjarnegara') returning id");
        UUID varietyId = insertReturningId("insert into coffee_varieties (name) values ('V " + suffix + "') returning id");

        return insertReturningId("""
                insert into purchases (supplier_id, farm_id, variety_id, purchase_date, price_per_kg, total_weight_kg, total_amount)
                values ('%s', '%s', '%s', date '2026-10-01', 35000, 50, 1750000) returning id
                """.formatted(supplierId, farmId, varietyId));
    }

    private static String cherryLotSql(UUID purchaseId, String lotCode) {
        return """
                insert into cherry_lots (purchase_id, lot_code, initial_weight_kg, remaining_weight_kg, status)
                values ('%s', '%s', 20, 20, 'AVAILABLE')""".formatted(purchaseId, lotCode);
    }

    private static String batchSql(UUID cherryLotId, String batchCode) {
        return """
                insert into processing_batches (cherry_lot_id, batch_code, processing_method, input_weight_kg, start_date, status)
                values ('%s', '%s', 'NATURAL', 5, date '2026-10-02', 'PLANNED')""".formatted(cherryLotId, batchCode);
    }

    private static String greenBeanLotSql(UUID processingBatchId, String lotCode) {
        return """
                insert into green_bean_lots (processing_batch_id, lot_code, initial_weight_kg, remaining_weight_kg, hulling_date, processing_method, status)
                values ('%s', '%s', 1, 1, date '2026-10-30', 'NATURAL', 'AVAILABLE')""".formatted(processingBatchId, lotCode);
    }

    private void insert(String sql) {
        entityManager.createNativeQuery(sql).executeUpdate();
    }

    private UUID insertReturningId(String sql) {
        return (UUID) entityManager.createNativeQuery(sql).getSingleResult();
    }

    private void assertRejectedBy(String indexName, String sql) {
        assertThatThrownBy(() -> insert(sql))
                .isInstanceOf(PersistenceException.class)
                .hasStackTraceContaining(indexName);
    }
}
