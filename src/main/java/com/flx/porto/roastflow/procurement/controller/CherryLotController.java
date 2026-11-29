package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.ResponseEntity;
import java.net.URI;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cherry-lots")
public class CherryLotController {

    private final CherryLotService cherryLotService;

    public CherryLotController(CherryLotService cherryLotService) {
        this.cherryLotService = cherryLotService;
    }

    @PostMapping
    public ResponseEntity<CherryLotResponse> create(
            @Valid @RequestBody CreateCherryLotRequest request
    ) {
        CherryLotResponse response = cherryLotService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/cherry-lots/" + response.id()))
                .body(response);
    }

    @GetMapping
    public PageResponse<CherryLotResponse> findAll(
            @Valid PageQuery query,
            @RequestParam(required = false) CherryLotStatus status
    ) {
        return cherryLotService.findAll(query, status);
    }

    @GetMapping("/{id}")
    public CherryLotResponse findById(@PathVariable UUID id) {
        return cherryLotService.findById(id);
    }
}