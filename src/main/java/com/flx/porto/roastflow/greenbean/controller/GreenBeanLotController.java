package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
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
    public List<GreenBeanLotResponse> findAll() {
        return greenBeanLotService.findAll();
    }

    @GetMapping("/{id}")
    public GreenBeanLotResponse findById(@PathVariable UUID id) {
        return greenBeanLotService.findById(id);
    }
}
