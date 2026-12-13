package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.common.SaleChannel;
import com.flx.porto.roastflow.sales.common.SaleStatus;
import com.flx.porto.roastflow.sales.model.dto.SaleResponse;
import com.flx.porto.roastflow.sales.model.dto.SaleSummaryResponse;
import com.flx.porto.roastflow.sales.service.SaleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SaleController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class SaleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SaleService saleService;

    private static SaleResponse sale(UUID id, SaleStatus status) {
        return new SaleResponse(id, "INV-2026-00001", SaleChannel.WALK_IN, status, LocalDate.of(2026, 11, 1), null, null, null, null, null, List.of(),
                new BigDecimal("85000"), BigDecimal.ZERO, null, BigDecimal.ZERO, new BigDecimal("85000"), PaymentMethod.CASH,
                new BigDecimal("100000"), new BigDecimal("15000"), null, null, OffsetDateTime.now());
    }

    @Test
    void shouldRecordASaleWithItsLocation() throws Exception {

        UUID id = UUID.randomUUID();
        when(saleService.create(any())).thenReturn(sale(id, SaleStatus.COMPLETED));

        mockMvc.perform(post("/api/v1/sales").contentType(MediaType.APPLICATION_JSON).content("""
                        {"saleDate":"2026-11-01","paymentMethod":"CASH","cashReceived":100000,
                         "lines":[{"lineType":"PACKAGED","sourceId":"%s","quantity":1}]}
                        """.formatted(UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/sales/" + id))
                .andExpect(jsonPath("$.changeDue").value(15000));
    }

    @Test
    void shouldRejectASaleWithoutLinesPaymentOrAValidLine() throws Exception {

        for (String body : List.of(
                "{\"saleDate\":\"2026-11-01\",\"paymentMethod\":\"CASH\",\"lines\":[]}",
                "{\"saleDate\":\"2026-11-01\",\"lines\":[{\"lineType\":\"PACKAGED\",\"sourceId\":\"%s\",\"quantity\":1}]}",
                "{\"saleDate\":\"2999-01-01\",\"paymentMethod\":\"QRIS\",\"lines\":[{\"lineType\":\"PACKAGED\",\"sourceId\":\"%s\",\"quantity\":1}]}",
                "{\"saleDate\":\"2026-11-01\",\"paymentMethod\":\"QRIS\",\"lines\":[{\"lineType\":\"PACKAGED\",\"sourceId\":\"%s\",\"quantity\":0}]}",
                "{\"saleDate\":\"2026-11-01\",\"paymentMethod\":\"QRIS\",\"discount\":-1,\"lines\":[{\"lineType\":\"PACKAGED\",\"sourceId\":\"%s\",\"quantity\":1}]}")) {
            mockMvc.perform(post("/api/v1/sales").contentType(MediaType.APPLICATION_JSON).content(body.formatted(UUID.randomUUID())))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(saleService);
    }

    @Test
    void shouldCancelWithAReasonAndReport409ForASecondCancel() throws Exception {

        UUID id = UUID.randomUUID();
        when(saleService.cancel(eq(id), any())).thenReturn(sale(id, SaleStatus.CANCELED))
                .thenThrow(new InvalidStateTransitionException("Sale INV-2026-00001 is already canceled"));

        mockMvc.perform(post("/api/v1/sales/{id}/cancel", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"canceledDate\":\"2026-11-01\",\"reason\":\"Salah input\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
        mockMvc.perform(post("/api/v1/sales/{id}/cancel", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"canceledDate\":\"2026-11-01\",\"reason\":\"Salah input\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/sales/{id}/cancel", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"canceledDate\":\"2026-11-01\",\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldSummarizeADateRange() throws Exception {

        when(saleService.summarize(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(new SaleSummaryResponse(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 3, new BigDecimal("255000"), List.of()));

        mockMvc.perform(get("/api/v1/sales/summary").param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saleCount").value(3));
        mockMvc.perform(get("/api/v1/sales/summary").param("from", "2026-11-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldTakeAnOrderWithItsLocationAndRequireTheCustomer() throws Exception {

        UUID id = UUID.randomUUID();
        when(saleService.createOrder(any())).thenReturn(sale(id, SaleStatus.RESERVED));
        String line = "[{\"lineType\":\"PACKAGED\",\"sourceId\":\"%s\",\"quantity\":1}]".formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/v1/sales/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"saleDate\":\"2026-11-01\",\"customerName\":\"Bu Rina\",\"customerPhone\":\"0812-3456\",\"shippingFee\":15000,\"lines\":" + line + "}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/sales/" + id));
        for (String customer : List.of("\"customerPhone\":\"0812\"", "\"customerName\":\"Bu Rina\",\"customerPhone\":\"call me\"",
                "\"customerName\":\"Bu Rina\",\"customerPhone\":\"0812\",\"shippingFee\":-1")) {
            mockMvc.perform(post("/api/v1/sales/orders").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"saleDate\":\"2026-11-01\"," + customer + ",\"lines\":" + line + "}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void shouldPayAndCompleteAnOrderAndReport409OutOfOrder() throws Exception {

        UUID id = UUID.randomUUID();
        when(saleService.pay(eq(id), any())).thenReturn(sale(id, SaleStatus.PAID));
        when(saleService.complete(id)).thenThrow(new InvalidStateTransitionException("Sale INV-2026-00001 is RESERVED; only a paid order can be completed"));

        mockMvc.perform(post("/api/v1/sales/{id}/pay", id).contentType(MediaType.APPLICATION_JSON).content("{\"paymentMethod\":\"QRIS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        mockMvc.perform(post("/api/v1/sales/{id}/pay", id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/sales/{id}/complete", id))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldFilterTheListByChannelAndStatus() throws Exception {

        when(saleService.findAll(any(), eq(null), eq(SaleChannel.ORDER), eq(SaleStatus.RESERVED)))
                .thenReturn(new com.flx.porto.roastflow.common.pagination.PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/sales").param("channel", "ORDER").param("status", "RESERVED"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/sales").param("status", "SHIPPED"))
                .andExpect(status().isBadRequest());
    }
}
