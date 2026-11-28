package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GreenBeanLotController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class GreenBeanLotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GreenBeanLotService greenBeanLotService;

    private GreenBeanLotResponse response(UUID id, String lotCode) {
        return new GreenBeanLotResponse(
                id,
                UUID.randomUUID(),
                null,
                null,
                ProcessingMethod.NATURAL,
                GreenBeanGrade.UNSORTED,
                lotCode,
                new BigDecimal("4.000"),
                new BigDecimal("4.000"),
                LocalDate.of(2026, 9, 3),
                LocalDate.of(2026, 9, 17),
                GreenBeanLotStatus.AVAILABLE,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );
    }

    @Test
    void shouldFindAllGreenBeanLots() throws Exception {

        when(greenBeanLotService.findAll()).thenReturn(List.of(
                response(UUID.randomUUID(), "GB-2026-0001"),
                response(UUID.randomUUID(), "GB-2026-0002")
        ));

        mockMvc.perform(get("/api/v1/green-bean-lots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].lotCode").value("GB-2026-0001"))
                .andExpect(jsonPath("$[1].lotCode").value("GB-2026-0002"));
    }

    @Test
    void shouldFindGreenBeanLotById() throws Exception {

        UUID id = UUID.randomUUID();

        when(greenBeanLotService.findById(id)).thenReturn(response(id, "GB-2026-0001"));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.lotCode").value("GB-2026-0001"))
                .andExpect(jsonPath("$.initialWeightKg").value(4.000))
                .andExpect(jsonPath("$.hullingDate").value("2026-09-03"))
                .andExpect(jsonPath("$.restingEndDate").value("2026-09-17"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void shouldReturn404WhenGreenBeanLotDoesNotExist() throws Exception {

        UUID id = UUID.randomUUID();

        when(greenBeanLotService.findById(id))
                .thenThrow(new ResourceNotFoundException("Green bean lot not found: " + id));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Green bean lot not found: " + id));
    }

    private static String purchasedLotJson(String processingMethod, String hullingDate) {
        return """
                {
                  "purchaseId": "%s",
                  "lotCode": "GB-BUY-001",
                  "initialWeightKg": 12.500,
                  "processingMethod": %s,
                  "hullingDate": %s
                }
                """.formatted(UUID.randomUUID(), processingMethod, hullingDate);
    }

    @Test
    void shouldCreatePurchasedGreenBeanLot() throws Exception {
        UUID id = UUID.randomUUID();
        when(greenBeanLotService.createFromPurchase(any(CreateGreenBeanLotRequest.class)))
                .thenReturn(response(id, "GB-BUY-001"));

        mockMvc.perform(post("/api/v1/green-bean-lots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchasedLotJson("\"WASHED\"", "null")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/green-bean-lots/" + id))
                .andExpect(jsonPath("$.lotCode").value("GB-BUY-001"));
    }

    @Test
    void shouldReturn400WhenPurchasedLotHasNoProcessingMethod() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchasedLotJson("null", "null")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("processingMethod: Processing method is required"));

        verifyNoInteractions(greenBeanLotService);
    }

    @Test
    void shouldReturn400WhenSellerHullingDateIsInTheFuture() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(purchasedLotJson("\"NATURAL\"", "\"" + LocalDate.now().plusDays(1) + "\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("hullingDate: Hulling date cannot be in the future"));

        verifyNoInteractions(greenBeanLotService);
    }

    @Test
    void shouldReturn400WhenSortingHasNoGoodWeight() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/sortings", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sortedDate": "2026-10-15", "inputWeightKg": 10.000, "defectWeightKg": 1.000 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("goodWeightKg: GOOD weight is required"));

        verifyNoInteractions(greenBeanLotService);
    }

    @Test
    void shouldReturn400WhenDispositionTypeIsMissing() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/dispositions", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "dispositionDate": "2026-10-20", "weightKg": 1.000 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("dispositionType: Disposition type is required"));

        verifyNoInteractions(greenBeanLotService);
    }

    @Test
    void shouldReturn400WhenWeighingHasNoReason() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/weighings", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-10-20", "measuredWeightKg": 9.600 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("reason: Reason is required"));

        verifyNoInteractions(greenBeanLotService);
    }

    @Test
    void shouldReturn400WhenWeighingReasonIsUnknown() throws Exception {
        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/weighings", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-10-20", "measuredWeightKg": 9.600, "reason": "THEFT" }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(greenBeanLotService);
    }
}
