package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/green-bean-lots")
public class GreenBeanLotController {

    private final GreenBeanLotService greenBeanLotService;

    public GreenBeanLotController(GreenBeanLotService greenBeanLotService) {
        this.greenBeanLotService = greenBeanLotService;
    }

    // Direct green bean purchase; lots from own processing are created by completing a batch.
    @PostMapping
    public ResponseEntity<GreenBeanLotResponse> createFromPurchase(
            @Valid @RequestBody CreateGreenBeanLotRequest request
    ) {
        GreenBeanLotResponse response = greenBeanLotService.createFromPurchase(request);

        return ResponseEntity
                .created(URI.create("/api/v1/green-bean-lots/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<GreenBeanLotResponse> findAll(
            @Valid PageQuery query,
            @RequestParam(required = false) GreenBeanGrade grade,
            @RequestParam(required = false) GreenBeanLotStatus status
    ) {
        return greenBeanLotService.findAll(query, grade, status);
    }

    @GetMapping("/{id}")
    public GreenBeanLotResponse findById(@PathVariable UUID id) {
        return greenBeanLotService.findById(id);
    }

    @GetMapping("/{id}/traceability")
    public GreenBeanTraceResponse trace(@PathVariable UUID id) {
        return greenBeanLotService.trace(id);
    }

    @PostMapping("/{id}/sortings")
    public ResponseEntity<GreenBeanSortingResponse> sort(
            @PathVariable UUID id,
            @Valid @RequestBody SortGreenBeanLotRequest request
    ) {
        GreenBeanSortingResponse response = greenBeanLotService.sort(id, request);

        return ResponseEntity
                .created(URI.create("/api/v1/green-bean-lots/" + id + "/sortings"))
                .body(response);
    }

    @GetMapping("/{id}/sortings")
    public List<GreenBeanSortingResponse> findSortings(@PathVariable UUID id) {
        return greenBeanLotService.findSortings(id);
    }

    @PostMapping("/{id}/dispositions")
    public ResponseEntity<GreenBeanDispositionResponse> dispose(
            @PathVariable UUID id,
            @Valid @RequestBody DisposeGreenBeanRequest request
    ) {
        GreenBeanDispositionResponse response = greenBeanLotService.dispose(id, request);

        return ResponseEntity
                .created(URI.create("/api/v1/green-bean-lots/" + id + "/dispositions"))
                .body(response);
    }

    @PostMapping("/{id}/weighings")
    public ResponseEntity<WeighingResponse> recordWeighing(
            @PathVariable UUID id,
            @Valid @RequestBody RecordWeighingRequest request
    ) {
        WeighingResponse response = greenBeanLotService.recordWeighing(id, request);

        return ResponseEntity
                .created(URI.create("/api/v1/green-bean-lots/" + id + "/weighings"))
                .body(response);
    }

    @GetMapping("/{id}/dispositions")
    public List<GreenBeanDispositionResponse> findDispositions(@PathVariable UUID id) {
        return greenBeanLotService.findDispositions(id);
    }

    @GetMapping("/{id}/weighings")
    public List<WeighingResponse> findWeighings(@PathVariable UUID id) {
        return greenBeanLotService.findWeighings(id);
    }
}
