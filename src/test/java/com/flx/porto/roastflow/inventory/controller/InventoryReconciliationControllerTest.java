package com.flx.porto.roastflow.inventory.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.model.dto.LotMismatch;
import com.flx.porto.roastflow.inventory.model.dto.ReconciliationResponse;
import com.flx.porto.roastflow.inventory.service.InventoryReconciliationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryReconciliationController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class InventoryReconciliationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryReconciliationService inventoryReconciliationService;

    @Test
    void shouldReturnReconciliationReport() throws Exception {
        when(inventoryReconciliationService.reconcile()).thenReturn(new ReconciliationResponse(3, 1, List.of(
                new LotMismatch(UUID.randomUUID(), InventoryLotType.CHERRY, "CH-2026-001",
                        new BigDecimal("10.000"), BigDecimal.ZERO, new BigDecimal("10.000")))));

        mockMvc.perform(get("/api/v1/inventory/reconciliation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkedLots").value(3))
                .andExpect(jsonPath("$.mismatchCount").value(1))
                .andExpect(jsonPath("$.mismatches[0].lotCode").value("CH-2026-001"))
                .andExpect(jsonPath("$.mismatches[0].differenceKg").value(10.000));
    }
}
