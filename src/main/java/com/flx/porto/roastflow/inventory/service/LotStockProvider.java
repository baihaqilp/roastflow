package com.flx.porto.roastflow.inventory.service;

import java.util.List;

// Implemented by each module that owns stock, so inventory can reconcile without reading their repositories.
public interface LotStockProvider {

    List<LotStock> currentStock();
}
