package com.flx.porto.roastflow.greenbean.model.dto;

import java.util.List;

public record GreenBeanCostInputs(List<GreenBeanLotCostInput> lots, List<SortingCostInput> sortings) {
}
