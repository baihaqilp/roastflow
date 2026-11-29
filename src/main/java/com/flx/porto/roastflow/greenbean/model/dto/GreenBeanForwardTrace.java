package com.flx.porto.roastflow.greenbean.model.dto;

import java.util.List;

// Flat lists linked by ids (sourceSortingId, goodLotId, defectLotId, greenBeanLotId); the caller assembles the tree.
public record GreenBeanForwardTrace(
        List<GreenBeanLotResponse> lots,
        List<GreenBeanSortingResponse> sortings,
        List<GreenBeanDispositionResponse> dispositions
) {

    public static GreenBeanForwardTrace empty() {
        return new GreenBeanForwardTrace(List.of(), List.of(), List.of());
    }
}
