package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/green-bean-lots")
public class GreenBeanLotController {

    private final GreenBeanLotService greenBeanLotService;

    public GreenBeanLotController(GreenBeanLotService greenBeanLotService) {
        this.greenBeanLotService = greenBeanLotService;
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
