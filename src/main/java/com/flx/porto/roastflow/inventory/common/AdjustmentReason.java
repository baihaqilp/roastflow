package com.flx.porto.roastflow.inventory.common;

// Why a re-weighing differed from the records; shared so loss can be reported per cause across lot types.
public enum AdjustmentReason {
    MOISTURE_LOSS,
    SPILLAGE,
    INPUT_ERROR,
    OTHER
}
