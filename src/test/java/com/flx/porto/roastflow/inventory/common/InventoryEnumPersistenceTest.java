package com.flx.porto.roastflow.inventory.common;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

// Enum names are stored as VARCHAR in inventory_transactions; renaming one orphans existing ledger rows.
class InventoryEnumPersistenceTest {

    @Test
    void shouldKeepPersistedTransactionTypeNames() {
        assertThat(Arrays.stream(InventoryTransactionType.values()).map(Enum::name))
                .containsExactlyInAnyOrder("IN", "OUT_PROCESSING", "OUT_ROASTING", "OUT_SORTING", "OUT_DISPOSAL",
                        "ADJUSTMENT_IN", "ADJUSTMENT_OUT", "OUT_PACKAGING", "OUT_SALE");
    }

    @Test
    void shouldKeepPersistedLotTypeNames() {
        assertThat(Arrays.stream(InventoryLotType.values()).map(Enum::name))
                .containsExactly("CHERRY", "GREEN_BEAN", "ROASTED_COFFEE", "PACKAGED_COFFEE");
    }
}
