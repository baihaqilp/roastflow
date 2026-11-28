package com.flx.porto.roastflow.inventory.controller;

import com.flx.porto.roastflow.inventory.model.dto.ReconciliationResponse;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryReconciliationController {

    private final InventoryReconciliationService inventoryReconciliationService;

    public InventoryReconciliationController(InventoryReconciliationService inventoryReconciliationService) {
        this.inventoryReconciliationService = inventoryReconciliationService;
    }

    @GetMapping("/reconciliation")
    public ReconciliationResponse reconcile() {
        return inventoryReconciliationService.reconcile();
    }
}
