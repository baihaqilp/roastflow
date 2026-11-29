package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.PackableProductResponse;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.service.PackagingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/packaging-runs")
public class PackagingRunController {

    private final PackagingService packagingService;

    public PackagingRunController(PackagingService packagingService) {
        this.packagingService = packagingService;
    }

    @PostMapping
    public ResponseEntity<PackagingRunResponse> create(@Valid @RequestBody CreatePackagingRunRequest request) {
        PackagingRunResponse response = packagingService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/packaging-runs/" + response.id())).body(response);
    }

    @GetMapping
    public PageResponse<PackagingRunResponse> findAll(@Valid PageQuery query) {
        return packagingService.findAll(query);
    }

    @GetMapping("/products")
    public List<PackableProductResponse> findPackableProducts() {
        return packagingService.findPackableProducts();
    }

    @GetMapping("/{id}")
    public PackagingRunResponse findById(@PathVariable UUID id) {
        return packagingService.findById(id);
    }
}
