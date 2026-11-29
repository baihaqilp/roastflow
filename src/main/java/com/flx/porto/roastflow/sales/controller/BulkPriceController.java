package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.common.BulkLotType;
import com.flx.porto.roastflow.sales.model.dto.BulkPriceResponse;
import com.flx.porto.roastflow.sales.model.dto.SetBulkPriceRequest;
import com.flx.porto.roastflow.sales.service.BulkPriceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bulk-prices")
public class BulkPriceController {

    private final BulkPriceService bulkPriceService;

    public BulkPriceController(BulkPriceService bulkPriceService) {
        this.bulkPriceService = bulkPriceService;
    }

    @GetMapping
    public PageResponse<BulkPriceResponse> findAll(@Valid PageQuery query) {
        return bulkPriceService.findAll(query);
    }

    @PutMapping("/{lotType}/{lotId}")
    public BulkPriceResponse set(@PathVariable BulkLotType lotType, @PathVariable UUID lotId,
                                 @Valid @RequestBody SetBulkPriceRequest request) {
        return bulkPriceService.set(lotType, lotId, request.pricePerKg());
    }

    @DeleteMapping("/{lotType}/{lotId}")
    public ResponseEntity<Void> remove(@PathVariable BulkLotType lotType, @PathVariable UUID lotId) {
        bulkPriceService.remove(lotType, lotId);
        return ResponseEntity.noContent().build();
    }
}
