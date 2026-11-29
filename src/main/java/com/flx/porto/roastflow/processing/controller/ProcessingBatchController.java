package com.flx.porto.roastflow.processing.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CancelProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.model.dto.ProcessingStepResponse;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.model.dto.StartDryingRequest;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.model.dto.ProcessingMethodResponse;
import java.util.Arrays;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/processing-batches")
public class ProcessingBatchController {

    private final ProcessingBatchService processingBatchService;

    public ProcessingBatchController(
            ProcessingBatchService processingBatchService
    ) {
        this.processingBatchService = processingBatchService;
    }

    @PostMapping
    public ResponseEntity<ProcessingBatchResponse> create(
            @Valid @RequestBody CreateProcessingBatchRequest request
    ) {
        ProcessingBatchResponse response =
                processingBatchService.create(request);

        URI location = URI.create(
                "/api/v1/processing-batches/" + response.id()
        );

        return ResponseEntity
                .created(location)
                .body(response);
    }

    @GetMapping
    public PageResponse<ProcessingBatchResponse> findAll(@Valid PageQuery query) {
        return processingBatchService.findAll(query);
    }

    @GetMapping("/methods")
    public List<ProcessingMethodResponse> methods() {
        return Arrays.stream(ProcessingMethod.values()).map(ProcessingMethodResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ProcessingBatchResponse findById(
            @PathVariable UUID id
    ) {
        return processingBatchService.findById(id);
    }

    @PostMapping("/{id}/start")
    public ProcessingBatchResponse startProcessing(
            @PathVariable UUID id
    ) {
        return processingBatchService.startProcessing(id);
    }

    @PostMapping("/{id}/start-drying")
    public ProcessingBatchResponse startDrying(
            @PathVariable UUID id,
            @Valid @RequestBody StartDryingRequest request
    ) {
        return processingBatchService.startDrying(id, request.dryingStartDate());
    }

    @PostMapping("/{id}/complete")
    public ProcessingBatchResponse complete(
            @PathVariable UUID id,
            @Valid @RequestBody CompleteProcessingBatchRequest request
    ) {
        return processingBatchService.complete(id, request);
    }

    @PostMapping("/{id}/steps")
    public ResponseEntity<ProcessingStepResponse> recordStep(
            @PathVariable UUID id,
            @Valid @RequestBody RecordProcessingStepRequest request
    ) {
        ProcessingStepResponse response = processingBatchService.recordStep(id, request);

        return ResponseEntity
                .created(URI.create("/api/v1/processing-batches/" + id + "/steps"))
                .body(response);
    }

    @GetMapping("/{id}/steps")
    public List<ProcessingStepResponse> findSteps(@PathVariable UUID id) {
        return processingBatchService.findSteps(id);
    }

    @PostMapping("/{id}/cancel")
    public ProcessingBatchResponse cancel(
            @PathVariable UUID id,
            @Valid @RequestBody CancelProcessingBatchRequest request
    ) {
        return processingBatchService.cancel(id, request);
    }
}
