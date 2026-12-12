package com.flx.porto.roastflow.costing.controller;

import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.CreateCostEntryRequest;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;
import com.flx.porto.roastflow.costing.service.CostingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/costing")
public class CostingController {

    private final CostingService costingService;

    public CostingController(CostingService costingService) {
        this.costingService = costingService;
    }

    @PostMapping("/entries")
    public ResponseEntity<CostEntryResponse> addEntry(@Valid @RequestBody CreateCostEntryRequest request) {
        CostEntryResponse response = costingService.addEntry(request);
        return ResponseEntity.created(URI.create("/api/v1/costing/entries?targetType=" + response.targetType()
                + "&targetId=" + response.targetId())).body(response);
    }

    @GetMapping("/entries")
    public List<CostEntryResponse> findEntries(@RequestParam CostTargetType targetType, @RequestParam UUID targetId) {
        return costingService.findEntries(targetType, targetId);
    }

    @DeleteMapping("/entries/{id}")
    public ResponseEntity<Void> deleteEntry(@PathVariable UUID id) {
        costingService.deleteEntry(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sales/{saleId}")
    public SaleCostingResponse costSale(@PathVariable UUID saleId) {
        return costingService.costSale(saleId);
    }
}
