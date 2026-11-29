package com.flx.porto.roastflow.traceability.controller;

import com.flx.porto.roastflow.traceability.model.dto.FarmForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse;
import com.flx.porto.roastflow.traceability.service.ForwardTraceabilityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/traceability")
public class ForwardTraceabilityController {

    private final ForwardTraceabilityService forwardTraceabilityService;

    public ForwardTraceabilityController(ForwardTraceabilityService forwardTraceabilityService) {
        this.forwardTraceabilityService = forwardTraceabilityService;
    }

    @GetMapping("/purchases/{id}")
    public PurchaseForwardTraceResponse tracePurchase(@PathVariable UUID id) {
        return forwardTraceabilityService.tracePurchase(id);
    }

    @GetMapping("/farms/{id}")
    public FarmForwardTraceResponse traceFarm(@PathVariable UUID id) {
        return forwardTraceabilityService.traceFarm(id);
    }
}
