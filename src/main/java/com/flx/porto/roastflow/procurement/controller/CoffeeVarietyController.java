package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CoffeeVarietyResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;
import com.flx.porto.roastflow.procurement.service.CoffeeVarietyService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.ResponseEntity;
import java.net.URI;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/coffee-varieties")
public class CoffeeVarietyController {

    private final CoffeeVarietyService coffeeVarietyService;

    public CoffeeVarietyController(
            CoffeeVarietyService coffeeVarietyService
    ) {
        this.coffeeVarietyService = coffeeVarietyService;
    }

    @PostMapping
    public ResponseEntity<CoffeeVarietyResponse> create(
            @Valid @RequestBody CreateCoffeeVarietyRequest request
    ) {
        CoffeeVarietyResponse response = coffeeVarietyService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/coffee-varieties/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<CoffeeVarietyResponse> findAll(@Valid PageQuery query, @RequestParam(required = false) String q) {
        return coffeeVarietyService.findAll(query, q);
    }

    @GetMapping("/{id}")
    public CoffeeVarietyResponse findById(
            @PathVariable UUID id
    ) {
        return coffeeVarietyService.findById(id);
    }
}