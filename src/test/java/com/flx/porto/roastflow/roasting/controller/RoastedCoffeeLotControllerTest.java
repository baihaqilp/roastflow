package com.flx.porto.roastflow.roasting.controller;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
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

@WebMvcTest(RoastedCoffeeLotController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RoastedCoffeeLotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoastedCoffeeLotService roastedCoffeeLotService;

    private static WeighingResponse weighing(UUID lotId) {
        return new WeighingResponse(UUID.randomUUID(), lotId, LocalDate.of(2026, 11, 2), new BigDecimal("8.200"),
                new BigDecimal("8.100"), new BigDecimal("-0.100"), AdjustmentReason.SPILLAGE, "Bag torn");
    }

    @Test
    void shouldRecordWeighingAndReturnCreatedWithLocation() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(roastedCoffeeLotService.recordWeighing(eq(lotId), any(RecordWeighingRequest.class))).thenReturn(weighing(lotId));

        mockMvc.perform(post("/api/v1/roasted-coffee-lots/{id}/weighings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-11-02", "measuredWeightKg": 8.100, "reason": "SPILLAGE", "notes": "Bag torn" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/roasted-coffee-lots/" + lotId + "/weighings"))
                .andExpect(jsonPath("$.recordedWeightKg").value(8.200))
                .andExpect(jsonPath("$.differenceKg").value(-0.100))
                .andExpect(jsonPath("$.reason").value("SPILLAGE"));
    }

    @Test
    void shouldReturn400WhenMeasuredWeightIsNegative() throws Exception {
        mockMvc.perform(post("/api/v1/roasted-coffee-lots/{id}/weighings", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-11-02", "measuredWeightKg": -1.000, "reason": "SPILLAGE" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("measuredWeightKg: Measured weight cannot be negative"));

        verifyNoInteractions(roastedCoffeeLotService);
    }

    @Test
    void shouldReturn422WhenWeighingBreaksBusinessRule() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(roastedCoffeeLotService.recordWeighing(eq(lotId), any(RecordWeighingRequest.class)))
                .thenThrow(new BusinessRuleViolationException("Measured weight cannot exceed the lot's initial weight"));

        mockMvc.perform(post("/api/v1/roasted-coffee-lots/{id}/weighings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-11-02", "measuredWeightKg": 50.000, "reason": "INPUT_ERROR" }
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Measured weight cannot exceed the lot's initial weight"));
    }

    @Test
    void shouldListWeighingsOfLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(roastedCoffeeLotService.findWeighings(lotId)).thenReturn(List.of(weighing(lotId)));

        mockMvc.perform(get("/api/v1/roasted-coffee-lots/{id}/weighings", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lotId").value(lotId.toString()));
    }

    @Test
    void shouldReturn404WhenRoastedCoffeeLotDoesNotExist() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(roastedCoffeeLotService.findWeighings(lotId))
                .thenThrow(new ResourceNotFoundException("Roasted coffee lot not found: " + lotId));

        mockMvc.perform(get("/api/v1/roasted-coffee-lots/{id}/weighings", lotId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Roasted coffee lot not found: " + lotId));
    }
}
