package com.flx.porto.roastflow.processing.common;

import java.util.List;

import static com.flx.porto.roastflow.processing.common.ProcessingStepType.DEPULPING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.FERMENTATION;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SOAKING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.SORTING;
import static com.flx.porto.roastflow.processing.common.ProcessingStepType.WASHING;

// Steps before drying, in the order they happen (docs/DOMAIN.md §4). A new method only adds an entry here.
public enum ProcessingMethod {

    NATURAL("NAT", List.of(SORTING)),
    HONEY("HON", List.of(DEPULPING, SORTING)),
    WASHED("WAS", List.of(DEPULPING, SORTING, WASHING, SOAKING)),
    ANAEROBIC_NATURAL("ANA", List.of(SORTING, FERMENTATION));

    private final String codeAbbreviation;
    private final List<ProcessingStepType> stepsBeforeDrying;

    ProcessingMethod(String codeAbbreviation, List<ProcessingStepType> stepsBeforeDrying) {
        this.codeAbbreviation = codeAbbreviation;
        this.stepsBeforeDrying = stepsBeforeDrying;
    }

    // The {METHOD} value in generated lot and batch codes (ADR-030).
    public String codeAbbreviation() {
        return codeAbbreviation;
    }

    public List<ProcessingStepType> stepsBeforeDrying() {
        return stepsBeforeDrying;
    }
}
