package com.flx.porto.roastflow.roasting.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastingTraceabilityResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/roasting-batches")
public class RoastingBatchController {

    private final RoastingBatchService roastingBatchService;

    public RoastingBatchController(RoastingBatchService roastingBatchService) {
        this.roastingBatchService = roastingBatchService;
    }

    @PostMapping
    public ResponseEntity<RoastingBatchResponse> create(@Valid @RequestBody CreateRoastingBatchRequest request) {
        RoastingBatchResponse response = roastingBatchService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/roasting-batches/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<RoastingBatchResponse> findAll(@Valid PageQuery query) {
        return roastingBatchService.findAll(query);
    }

    @GetMapping("/{id}")
    public RoastingBatchResponse findById(@PathVariable UUID id) {
        return roastingBatchService.findById(id);
    }

    @GetMapping("/{id}/traceability")
    public RoastingTraceabilityResponse trace(@PathVariable UUID id) {
        return roastingBatchService.trace(id);
    }
}
