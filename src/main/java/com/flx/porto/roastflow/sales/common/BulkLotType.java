package com.flx.porto.roastflow.sales.common;

// The two kinds of lot that can be sold loose by weight; DEFECT green bean is never one of them (ADR-031).
public enum BulkLotType {
    GREEN_BEAN,
    ROASTED_COFFEE
}
