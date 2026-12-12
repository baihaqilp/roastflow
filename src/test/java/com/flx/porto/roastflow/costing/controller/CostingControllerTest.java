package com.flx.porto.roastflow.costing.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.costing.common.CostCategory;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.ProductProfitReport;
import com.flx.porto.roastflow.costing.model.dto.PurchaseCostingResponse;
import com.flx.porto.roastflow.costing.model.dto.PurchaseProfit;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;
import com.flx.porto.roastflow.costing.service.CostingService;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.sales.common.SaleStatus;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CostingController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CostingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CostingService costingService;

    @Test
    void shouldAddACostEntryAndPointToTheBatchEntries() throws Exception {

        UUID batch = UUID.randomUUID();
        when(costingService.addEntry(any())).thenReturn(new CostEntryResponse(UUID.randomUUID(), CostTargetType.ROASTING_BATCH, batch,
                CostCategory.ENERGY, new BigDecimal("15000"), "Gas", OffsetDateTime.now()));

        mockMvc.perform(post("/api/v1/costing/entries").contentType(MediaType.APPLICATION_JSON).content("""
                        {"targetType":"ROASTING_BATCH","targetId":"%s","category":"ENERGY","amount":15000,"notes":"Gas"}
                        """.formatted(batch)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/costing/entries?targetType=ROASTING_BATCH&targetId=" + batch));
    }

    @Test
    void shouldRejectAZeroAmountAnUnknownCategoryOrMissingTarget() throws Exception {

        for (String body : List.of(
                "{\"targetType\":\"ROASTING_BATCH\",\"targetId\":\"%s\",\"category\":\"ENERGY\",\"amount\":0}",
                "{\"targetType\":\"ROASTING_BATCH\",\"targetId\":\"%s\",\"category\":\"TAX\",\"amount\":10}",
                "{\"targetType\":\"ROASTING_BATCH\",\"category\":\"ENERGY\",\"amount\":10,\"x\":\"%s\"}",
                "{\"targetType\":\"ROASTING_BATCH\",\"targetId\":\"%s\",\"category\":\"ENERGY\",\"amount\":10.001}")) {
            mockMvc.perform(post("/api/v1/costing/entries").contentType(MediaType.APPLICATION_JSON).content(body.formatted(UUID.randomUUID())))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(costingService);
    }

    @Test
    void shouldListAndDeleteEntriesAndCostASale() throws Exception {

        UUID batch = UUID.randomUUID();
        UUID entry = UUID.randomUUID();
        UUID sale = UUID.randomUUID();
        when(costingService.findEntries(CostTargetType.PROCESSING_BATCH, batch)).thenReturn(List.of());
        when(costingService.costSale(sale)).thenReturn(new SaleCostingResponse(sale, "INV-2026-00001", SaleStatus.COMPLETED, List.of(),
                new BigDecimal("170000"), new BigDecimal("108250"), new BigDecimal("61750"), new BigDecimal("36.32")));

        mockMvc.perform(get("/api/v1/costing/entries").param("targetType", "PROCESSING_BATCH").param("targetId", batch.toString()))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/costing/entries/{id}", entry)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/costing/sales/{id}", sale))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profit").value(61750))
                .andExpect(jsonPath("$.marginPercent").value(36.32));

        verify(costingService).deleteEntry(entry);
    }

    @Test
    void shouldServeTheReportsAndRejectAMissingOrMalformedDate() throws Exception {

        UUID purchase = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 11, 1);
        when(costingService.productReport(day, day.plusDays(29))).thenReturn(new ProductProfitReport(day, day.plusDays(29), List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null));
        when(costingService.purchaseReport()).thenReturn(List.of());
        when(costingService.purchaseDetail(purchase)).thenReturn(new PurchaseCostingResponse(new PurchaseProfit(purchase, day, "Pak Budi",
                PurchaseCommodity.CHERRY, new BigDecimal("100"), new BigDecimal("700000"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, null), List.of()));

        mockMvc.perform(get("/api/v1/costing/products").param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.to").value("2026-11-30"));
        mockMvc.perform(get("/api/v1/costing/purchases")).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mockMvc.perform(get("/api/v1/costing/purchases/{id}", purchase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purchase.purchaseAmount").value(700000));
        mockMvc.perform(get("/api/v1/costing/products").param("from", "2026-11-01")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/costing/products").param("from", "2026-11-01").param("to", "30-11-2026"))
                .andExpect(status().isBadRequest());
    }
}
