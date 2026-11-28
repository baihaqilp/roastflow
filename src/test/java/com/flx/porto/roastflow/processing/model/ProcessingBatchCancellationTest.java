package com.flx.porto.roastflow.processing.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ProcessingBatchCancellationTest {

    private static final LocalDate START = LocalDate.of(2026, 10, 1);

    private static ProcessingBatch plannedBatch() {
        return new ProcessingBatch(mock(CherryLot.class), "PB-CANCEL", ProcessingMethod.NATURAL, new BigDecimal("20.000"), START);
    }

    @Test
    void shouldReturnCherryWhenPlannedBatchIsCanceled() {

        ProcessingBatch batch = plannedBatch();

        boolean returnsCherry = batch.cancel(LocalDate.of(2026, 9, 28), "Supplier delivered wet cherry");

        assertThat(returnsCherry).isTrue();
        assertThat(batch.getStatus()).isEqualTo(ProcessingStatus.CANCELED);
        assertThat(batch.getCanceledDate()).isEqualTo(LocalDate.of(2026, 9, 28));
        assertThat(batch.getCancellationReason()).isEqualTo("Supplier delivered wet cherry");
    }

    @Test
    void shouldNotReturnCherryWhenBatchIsCanceledDuringProcessing() {

        ProcessingBatch batch = plannedBatch();
        batch.startProcessing();
        batch.recordStep(ProcessingStepType.SORTING, START, null, null, null);

        assertThat(batch.cancel(START.plusDays(1), "Mould during fermentation")).isFalse();
        assertThat(batch.getStatus()).isEqualTo(ProcessingStatus.CANCELED);
    }

    @Test
    void shouldRejectCancelingWhileDrying() {

        ProcessingBatch batch = plannedBatch();
        batch.startProcessing();
        batch.recordStep(ProcessingStepType.SORTING, START, null, null, null);
        batch.startDrying(START.plusDays(1));

        assertThatThrownBy(() -> batch.cancel(START.plusDays(2), "Rain"))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessage("Only PLANNED or PROCESSING batches can be canceled");
        assertThat(batch.getStatus()).isEqualTo(ProcessingStatus.DRYING);
    }

    @Test
    void shouldRejectCancelingTwice() {

        ProcessingBatch batch = plannedBatch();
        batch.cancel(START, "Duplicate entry");

        assertThatThrownBy(() -> batch.cancel(START, "Again"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldRequireCancellationReason() {

        assertThatThrownBy(() -> plannedBatch().cancel(START, " "))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cancellation reason is required");
    }

    @Test
    void shouldRejectCancellationDatedBeforeLastRecordedStep() {

        ProcessingBatch batch = plannedBatch();
        batch.startProcessing();
        batch.recordStep(ProcessingStepType.SORTING, START.plusDays(2), null, null, null);

        assertThatThrownBy(() -> batch.cancel(START.plusDays(1), "Mould"))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Cancellation date cannot be before 2026-10-03");
    }
}
