package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.CancelSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateOrderRequest;
import com.flx.porto.roastflow.sales.model.dto.PaySaleRequest;
import com.flx.porto.roastflow.sales.model.dto.CreateSaleRequest;
import com.flx.porto.roastflow.sales.model.dto.SaleListItemResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.model.dto.SellableResponse;
import com.flx.porto.roastflow.sales.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sales")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping
    public ResponseEntity<SaleResponse> create(@Valid @RequestBody CreateSaleRequest request) {
        SaleResponse response = saleService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/sales/" + response.id())).body(response);
    }

    @PostMapping("/orders")
    public ResponseEntity<SaleResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        SaleResponse response = saleService.createOrder(request);
        return ResponseEntity.created(URI.create("/api/v1/sales/" + response.id())).body(response);
    }

    @GetMapping
    public PageResponse<SaleListItemResponse> findAll(@Valid PageQuery query,
                                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                                      @RequestParam(required = false) SaleChannel channel,
                                                      @RequestParam(required = false) SaleStatus status) {
        return saleService.findAll(query, date, channel, status);
    }

    @PostMapping("/{id}/pay")
    public SaleResponse pay(@PathVariable UUID id, @Valid @RequestBody PaySaleRequest request) {
        return saleService.pay(id, request);
    }

    @PostMapping("/{id}/complete")
    public SaleResponse complete(@PathVariable UUID id) {
        return saleService.complete(id);
    }

    @GetMapping("/sellable")
    public SellableResponse findSellable() {
        return saleService.findSellable();
    }

    @GetMapping("/summary")
    public SaleSummaryResponse summarize(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return saleService.summarize(from, to);
    }

    @GetMapping("/{id}")
    public SaleResponse findById(@PathVariable UUID id) {
        return saleService.findById(id);
    }

    @PostMapping("/{id}/cancel")
    public SaleResponse cancel(@PathVariable UUID id, @Valid @RequestBody CancelSaleRequest request) {
        return saleService.cancel(id, request);
    }
}
