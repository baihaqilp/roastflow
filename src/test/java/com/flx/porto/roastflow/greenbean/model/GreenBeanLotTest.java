package com.flx.porto.roastflow.greenbean.model;

import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class GreenBeanLotTest {

    private static final LocalDate DRYING_START = LocalDate.of(2026, 8, 10);
    private static final LocalDate DRYING_END = LocalDate.of(2026, 9, 1);

    private ProcessingBatch plannedBatch() {
        return new ProcessingBatch(
                mock(CherryLot.class),
                "PB-2026-001",
                ProcessingMethod.NATURAL,
                new BigDecimal("25.000"),
                LocalDate.of(2026, 8, 1)
        );
    }

    private ProcessingBatch completedBatch() {
        ProcessingBatch batch = plannedBatch();
        batch.startProcessing();
        batch.startDrying(DRYING_START);
        batch.complete(DRYING_END, new BigDecimal("5.000"));
        return batch;
    }

    private GreenBeanLot createLot(LocalDate hullingDate) {
        return new GreenBeanLot(completedBatch(), "GB-2026-0001", hullingDate);
    }

    @Test
    void shouldTakeInitialWeightFromBatchOutputWhenCreated() {

        GreenBeanLot lot = createLot(LocalDate.of(2026, 9, 3));

        assertThat(lot.getLotCode()).isEqualTo("GB-2026-0001");
        assertThat(lot.getInitialWeightKg()).isEqualByComparingTo("5.000");
        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("5.000");
        assertThat(lot.getHullingDate()).isEqualTo(LocalDate.of(2026, 9, 3));
        assertThat(lot.getStatus()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
    }

    @Test
    void shouldAllowHullingOnSameDayAsDryingEnd() {

        GreenBeanLot lot = createLot(DRYING_END);

        assertThat(lot.getHullingDate()).isEqualTo(DRYING_END);
    }

    @Test
    void shouldRejectWhenBatchIsNotCompleted() {

        ProcessingBatch batch = plannedBatch();

        assertThatThrownBy(() ->
                new GreenBeanLot(batch, "GB-2026-0001", DRYING_END))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Green bean lot can only be created from a COMPLETED processing batch");
    }

    @Test
    void shouldRejectWhenHullingDateIsBeforeDryingEnd() {

        assertThatThrownBy(() -> createLot(DRYING_END.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hulling date cannot be before drying end date");
    }

    @Test
    void shouldRejectWhenHullingDateIsNull() {

        assertThatThrownBy(() -> createLot(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hulling date is required");
    }

    @Test
    void shouldEndRestingFourteenDaysAfterHulling() {

        GreenBeanLot lot = createLot(LocalDate.of(2026, 9, 1));

        assertThat(lot.getRestingEndDate()).isEqualTo(LocalDate.of(2026, 9, 15));
    }

    @Test
    void shouldNotBeReadyForRoastingWhenRestedLessThan14Days() {

        // Example from DOMAIN.md: hulled 1 Sep, today 10 Sep -> 9 days -> not ready
        GreenBeanLot lot = createLot(LocalDate.of(2026, 9, 1));

        assertThat(lot.isReadyForRoasting(LocalDate.of(2026, 9, 10))).isFalse();
        assertThat(lot.isReadyForRoasting(LocalDate.of(2026, 9, 14))).isFalse();
    }

    @Test
    void shouldBeReadyForRoastingWhenRestedExactly14Days() {

        GreenBeanLot lot = createLot(LocalDate.of(2026, 9, 1));

        assertThat(lot.isReadyForRoasting(LocalDate.of(2026, 9, 15))).isTrue();
        assertThat(lot.isReadyForRoasting(LocalDate.of(2026, 10, 1))).isTrue();
    }

    @Test
    void shouldDecreaseRemainingWeightAndStayAvailable() {

        GreenBeanLot lot = createLot(DRYING_END);

        lot.decreaseRemainingWeight(new BigDecimal("1.250"));

        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("3.750");
        assertThat(lot.getStatus()).isEqualTo(GreenBeanLotStatus.AVAILABLE);
    }

    @Test
    void shouldBecomeDepletedWhenRemainingWeightReachesZero() {

        GreenBeanLot lot = createLot(DRYING_END);

        lot.decreaseRemainingWeight(new BigDecimal("5.000"));

        assertThat(lot.getRemainingWeightKg()).isEqualByComparingTo("0");
        assertThat(lot.getStatus()).isEqualTo(GreenBeanLotStatus.DEPLETED);
    }

    @Test
    void shouldRejectDecreaseWhenQuantityExceedsRemaining() {

        GreenBeanLot lot = createLot(DRYING_END);

        assertThatThrownBy(() ->
                lot.decreaseRemainingWeight(new BigDecimal("5.001")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Quantity exceeds remaining green bean lot weight");
    }

    @Test
    void shouldRejectDecreaseWhenQuantityIsZero() {

        GreenBeanLot lot = createLot(DRYING_END);

        assertThatThrownBy(() ->
                lot.decreaseRemainingWeight(BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Quantity must be greater than zero");
    }
}
