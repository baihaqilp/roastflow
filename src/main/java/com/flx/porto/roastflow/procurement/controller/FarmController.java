package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.FarmResponse;
import com.flx.porto.roastflow.procurement.service.FarmService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.ResponseEntity;
import java.net.URI;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/farms")
public class FarmController {

    private final FarmService farmService;

    public FarmController(FarmService farmService) {
        this.farmService = farmService;
    }

    @PostMapping
    public ResponseEntity<FarmResponse> create(
            @Valid @RequestBody CreateFarmRequest request
    ) {
        FarmResponse response = farmService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/farms/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<FarmResponse> findAll(@Valid PageQuery query, @RequestParam(required = false) String q) {
        return farmService.findAll(query, q);
    }

    @GetMapping("/{id}")
    public FarmResponse findById(@PathVariable UUID id){
        return farmService.findById(id);
    }
}
