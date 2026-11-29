package com.flx.porto.roastflow.sales.controller;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.sales.common.Grind;
import com.flx.porto.roastflow.sales.common.PackagingRunStatus;
import com.flx.porto.roastflow.sales.model.dto.PackableProductResponse;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.service.PackagingService;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PackagingRunController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class PackagingRunControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PackagingService packagingService;

    @Test
    void shouldRecordAPackagingRunWithItsLocationAndLoss() throws Exception {

        UUID id = UUID.randomUUID();
        when(packagingService.create(any())).thenReturn(new PackagingRunResponse(id, "PK-2026-0001", UUID.randomUUID(), "Natural 250 g",
                250, Grind.BEAN, UUID.randomUUID(), "RB-2026-0001", LocalDate.of(2026, 10, 21), 8, 8, new BigDecimal("2.000"),
                new BigDecimal("2.080"), new BigDecimal("0.080"), PackagingRunStatus.AVAILABLE, OffsetDateTime.now()));

        mockMvc.perform(post("/api/v1/packaging-runs").contentType(MediaType.APPLICATION_JSON).content("""
                        {"productId":"%s","roastedCoffeeLotId":"%s","packedDate":"2026-10-21","pcs":8,"roastedUsedKg":2.080}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/packaging-runs/" + id))
                .andExpect(jsonPath("$.packagingLossKg").value(0.080))
                .andExpect(jsonPath("$.price").doesNotExist());
    }

    @Test
    void shouldRejectZeroPiecesAFutureDateAndFourDecimals() throws Exception {

        for (String body : List.of(
                "{\"productId\":\"%s\",\"roastedCoffeeLotId\":\"%s\",\"packedDate\":\"2026-10-21\",\"pcs\":0,\"roastedUsedKg\":1}",
                "{\"productId\":\"%s\",\"roastedCoffeeLotId\":\"%s\",\"packedDate\":\"2999-01-01\",\"pcs\":1,\"roastedUsedKg\":1}",
                "{\"productId\":\"%s\",\"roastedCoffeeLotId\":\"%s\",\"packedDate\":\"2026-10-21\",\"pcs\":1,\"roastedUsedKg\":1.0001}")) {
            mockMvc.perform(post("/api/v1/packaging-runs").contentType(MediaType.APPLICATION_JSON)
                            .content(body.formatted(UUID.randomUUID(), UUID.randomUUID())))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(packagingService);
    }

    @Test
    void shouldReturn422WhenLessThanTheNetWeightIsUsed() throws Exception {

        when(packagingService.create(any())).thenThrow(new BusinessRuleViolationException("Roasted coffee used (0.9 kg) is less than 4 x 250 g = 1 kg"));

        mockMvc.perform(post("/api/v1/packaging-runs").contentType(MediaType.APPLICATION_JSON).content("""
                        {"productId":"%s","roastedCoffeeLotId":"%s","packedDate":"2026-10-21","pcs":4,"roastedUsedKg":0.9}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void shouldListPackableProductsWithoutPrices() throws Exception {

        when(packagingService.findPackableProducts()).thenReturn(List.of(new PackableProductResponse(UUID.randomUUID(), "Natural 250 g", 250, Grind.BEAN)));

        mockMvc.perform(get("/api/v1/packaging-runs/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Natural 250 g"))
                .andExpect(jsonPath("$[0].price").doesNotExist());
    }
}
