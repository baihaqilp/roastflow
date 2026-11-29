package com.flx.porto.roastflow.processing.model.dto;

import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;

import java.util.List;

// Lets clients show the next valid step without copying the per-method order from ProcessingMethod.
public record ProcessingMethodResponse(ProcessingMethod method, List<ProcessingStepType> stepsBeforeDrying) {

    public static ProcessingMethodResponse from(ProcessingMethod method) {
        return new ProcessingMethodResponse(method, method.stepsBeforeDrying());
    }
}
