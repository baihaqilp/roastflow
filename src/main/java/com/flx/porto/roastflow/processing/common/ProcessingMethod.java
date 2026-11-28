package com.flx.porto.roastflow.processing.common;

import java.util.List;

import static com.flx.porto.roastflow.processing.common.ProcessingStepType.DEPULPING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.FERMENTATION;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SOAKING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SORTING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.WASHING;

// Steps before drying, in the order they happen (docs/DOMAIN.md §4). A new method only adds an entry here.
public enum ProcessingMethod {

    NATURAL(List.of(SORTING)),
    HONEY(List.of(DEPULPING, SORTING)),
    WASHED(List.of(DEPULPING, SORTING, WASHING, SOAKING)),
    ANAEROBIC_NATURAL(List.of(SORTING, FERMENTATION));

    private final List<ProcessingStepType> stepsBeforeDrying;

    ProcessingMethod(List<ProcessingStepType> stepsBeforeDrying) {
        this.stepsBeforeDrying = stepsBeforeDrying;
    }

    public List<ProcessingStepType> stepsBeforeDrying() {
        return stepsBeforeDrying;
    }
}
