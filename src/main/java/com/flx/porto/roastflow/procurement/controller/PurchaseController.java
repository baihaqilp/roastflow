package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.ResponseEntity;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @PostMapping
    public ResponseEntity<PurchaseResponse> create(
            @Valid @RequestBody CreatePurchaseRequest request
    ) {
        PurchaseResponse response = purchaseService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/purchases/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<PurchaseResponse> findAll(@Valid PageQuery query) {
        return purchaseService.findAll(query);
    }

    @GetMapping("/{id}")
    public PurchaseResponse findById(
            @PathVariable UUID id
    ) {
        return purchaseService.findById(id);
    }
}