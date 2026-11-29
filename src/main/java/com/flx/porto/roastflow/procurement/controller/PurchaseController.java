package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse create(
            @Valid @RequestBody CreatePurchaseRequest request
    ) {
        return purchaseService.create(request);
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