package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.sales.model.dto.BusinessProfileResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateBusinessProfileRequest;
import com.flx.porto.roastflow.sales.service.BusinessProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/business-profile")
public class BusinessProfileController {

    private final BusinessProfileService businessProfileService;

    public BusinessProfileController(BusinessProfileService businessProfileService) {
        this.businessProfileService = businessProfileService;
    }

    @GetMapping
    public BusinessProfileResponse get() {
        return businessProfileService.get();
    }

    @PutMapping
    public BusinessProfileResponse update(@Valid @RequestBody UpdateBusinessProfileRequest request) {
        return businessProfileService.update(request);
    }
}
