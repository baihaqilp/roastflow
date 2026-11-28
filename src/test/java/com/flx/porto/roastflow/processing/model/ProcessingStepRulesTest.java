package com.flx.porto.roastflow.processing.model;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.flx.porto.roastflow.processing.common.ProcessingStepType.DEPULPING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.FERMENTATION;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SOAKING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SORTING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.WASHING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ProcessingStepRulesTest {

    private static final LocalDate START = LocalDate.of(2026, 10, 1);

    private static ProcessingBatch processingBatch(ProcessingMethod method) {
        ProcessingBatch batch = new ProcessingBatch(mock(CherryLot.class), "PB-STEP", method, new BigDecimal("50.000"), START);
        batch.startProcessing();
        return batch;
    }

    @Test
    void shouldRecordWashedStepsInOrderWithSequenceNumbers() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.WASHED);

        batch.recordStep(DEPULPING, START, null, new BigDecimal("30.000"), null);
        batch.recordStep(SORTING, START, null, new BigDecimal("27.500"), "Floaters removed");
        batch.recordStep(WASHING, START.plusDays(1), null, null, null);
        // Soaked cherry absorbs water, so a heavier weight is valid.
        ProcessingStep soaking = batch.recordStep(SOAKING, START.plusDays(1), START.plusDays(2), new BigDecimal("29.000"), null);

        assertThat(batch.getSteps()).extracting(ProcessingStep::getStepType)
                .containsExactly(DEPULPING, SORTING, WASHING, SOAKING);
        assertThat(soaking.getSequenceNo()).isEqualTo(4);
        assertThat(batch.getSteps().get(1).getNotes()).isEqualTo("Floaters removed");
    }

    @Test
    void shouldRejectStepOutOfMethodOrder() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.WASHED);

        assertThatThrownBy(() -> batch.recordStep(SORTING, START, null, null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Next WASHED step must be DEPULPING, not SORTING");
    }

    @Test
    void shouldRejectStepThatDoesNotBelongToMethod() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.NATURAL);
        batch.recordStep(SORTING, START, null, null, null);

        assertThatThrownBy(() -> batch.recordStep(FERMENTATION, START, null, null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("All NATURAL steps are already recorded; start drying next");
    }

    @Test
    void shouldRejectStepBeforeProcessingStarts() {

        ProcessingBatch batch = new ProcessingBatch(mock(CherryLot.class), "PB-STEP", ProcessingMethod.NATURAL,
                new BigDecimal("50.000"), START);

        assertThatThrownBy(() -> batch.recordStep(SORTING, START, null, null, null))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessage("Processing steps can only be recorded while the batch is PROCESSING");
    }

    @Test
    void shouldRejectStepDatedBeforePreviousStepEnded() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.ANAEROBIC_NATURAL);
        batch.recordStep(SORTING, START, START.plusDays(1), null, null);

        assertThatThrownBy(() -> batch.recordStep(FERMENTATION, START, null, null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Step start date cannot be before 2026-10-02");
    }

    @Test
    void shouldRejectStepDatedBeforeBatchStart() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.NATURAL);

        assertThatThrownBy(() -> batch.recordStep(SORTING, START.minusDays(1), null, null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Step start date cannot be before 2026-10-01");
    }

    @Test
    void shouldRejectStepEndingBeforeItStarts() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.NATURAL);

        assertThatThrownBy(() -> batch.recordStep(SORTING, START.plusDays(2), START.plusDays(1), null, null))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Step end date cannot be before step start date");
    }

    @Test
    void shouldRejectDryingBeforeAllStepsAreRecorded() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.ANAEROBIC_NATURAL);
        batch.recordStep(SORTING, START, null, null, null);

        assertThatThrownBy(() -> batch.startDrying(START.plusDays(5)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("FERMENTATION must be recorded before drying");
        assertThat(batch.getStatus()).isEqualTo(ProcessingStatus.PROCESSING);
    }

    @Test
    void shouldRejectDryingBeforeLastStepEnded() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.ANAEROBIC_NATURAL);
        batch.recordStep(SORTING, START, null, null, null);
        batch.recordStep(FERMENTATION, START, START.plusDays(5), null, null);

        assertThatThrownBy(() -> batch.startDrying(START.plusDays(4)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage("Drying start date cannot be before the last processing step (2026-10-06)");
    }

    @Test
    void shouldStartDryingAfterAllStepsAreRecorded() {

        ProcessingBatch batch = processingBatch(ProcessingMethod.HONEY);
        batch.recordStep(DEPULPING, START, null, null, null);
        batch.recordStep(SORTING, START, null, null, null);

        batch.startDrying(START.plusDays(1));

        assertThat(batch.getStatus()).isEqualTo(ProcessingStatus.DRYING);
    }
}
