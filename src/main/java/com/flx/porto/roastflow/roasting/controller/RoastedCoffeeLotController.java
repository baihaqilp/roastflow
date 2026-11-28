package com.flx.porto.roastflow.roasting.controller;

import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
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
@RequestMapping("/api/v1/roasted-coffee-lots")
public class RoastedCoffeeLotController {

    private final RoastedCoffeeLotService roastedCoffeeLotService;

    public RoastedCoffeeLotController(RoastedCoffeeLotService roastedCoffeeLotService) {
        this.roastedCoffeeLotService = roastedCoffeeLotService;
    }

    @PostMapping("/{id}/weighings")
    public ResponseEntity<WeighingResponse> recordWeighing(
            @PathVariable UUID id,
            @Valid @RequestBody RecordWeighingRequest request
    ) {
        WeighingResponse response = roastedCoffeeLotService.recordWeighing(id, request);

        return ResponseEntity
                .created(URI.create("/api/v1/roasted-coffee-lots/" + id + "/weighings"))
                .body(response);
    }

    @GetMapping("/{id}/weighings")
    public List<WeighingResponse> findWeighings(@PathVariable UUID id) {
        return roastedCoffeeLotService.findWeighings(id);
    }
}
