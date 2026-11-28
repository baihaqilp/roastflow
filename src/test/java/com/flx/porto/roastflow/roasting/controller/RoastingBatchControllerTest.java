package com.flx.porto.roastflow.roasting.controller;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.roasting.common.RoastLevel;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoastingBatchController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RoastingBatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoastingBatchService roastingBatchService;

    private static String roastJson(String roastLevel) {
        return """
                {
                  "batchCode": "RB-2026-001",
                  "greenBeanLotId": "%s",
                  "roastDate": "2026-11-01",
                  "inputWeightKg": 1.250,
                  "outputWeightKg": 1.010,
                  "roastLevel": %s,
                  "profileNotes": "Drop at 205 C"
                }
                """.formatted(UUID.randomUUID(), roastLevel);
    }

    @Test
    void shouldCreateRoastingBatch() throws Exception {
        UUID id = UUID.randomUUID();
        when(roastingBatchService.create(any(CreateRoastingBatchRequest.class))).thenReturn(new RoastingBatchResponse(
                id, "RB-2026-001", UUID.randomUUID(), LocalDate.of(2026, 11, 1),
                new BigDecimal("1.250"), new BigDecimal("1.010"), new BigDecimal("0.240"), new BigDecimal("19.20"),
                RoastLevel.MEDIUM, "Drop at 205 C", UUID.randomUUID(), new BigDecimal("1.010"), OffsetDateTime.now()));

        mockMvc.perform(post("/api/v1/roasting-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roastJson("\"MEDIUM\"")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/roasting-batches/" + id))
                .andExpect(jsonPath("$.roastLossPercent").value(19.20))
                .andExpect(jsonPath("$.roastLevel").value("MEDIUM"));
    }

    @Test
    void shouldReturn400WhenRoastLevelIsMissing() throws Exception {
        mockMvc.perform(post("/api/v1/roasting-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roastJson("null")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("roastLevel: Roast level is required"));

        verifyNoInteractions(roastingBatchService);
    }

    @Test
    void shouldReturn400WhenRoastLevelIsUnknown() throws Exception {
        mockMvc.perform(post("/api/v1/roasting-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roastJson("\"CITY_PLUS\"")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(roastingBatchService);
    }

    @Test
    void shouldReturn422WhenLotIsNotSorted() throws Exception {
        when(roastingBatchService.create(any(CreateRoastingBatchRequest.class)))
                .thenThrow(new BusinessRuleViolationException("Only GOOD lots can be roasted; sort the lot first"));

        mockMvc.perform(post("/api/v1/roasting-batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(roastJson("\"DARK\"")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Only GOOD lots can be roasted; sort the lot first"));
    }

    @Test
    void shouldReturn404WhenTracingUnknownRoastingBatch() throws Exception {
        UUID id = UUID.randomUUID();
        when(roastingBatchService.trace(id)).thenThrow(new ResourceNotFoundException("Roasting batch not found: " + id));

        mockMvc.perform(get("/api/v1/roasting-batches/{id}/traceability", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Roasting batch not found: " + id));
    }
}
