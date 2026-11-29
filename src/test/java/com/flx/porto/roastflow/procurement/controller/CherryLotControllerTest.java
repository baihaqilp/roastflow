package com.flx.porto.roastflow.procurement.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.argThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CherryLotController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CherryLotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CherryLotService cherryLotService;


    @SafeVarargs
    private static <T> PageResponse<T> page(T... items) {
        return new PageResponse<>(List.of(items), 0, 20, items.length, 1);
    }

    @Test
    void shouldCreateCherryLot() throws Exception {

        UUID purchaseId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        CherryLotResponse response =
                new CherryLotResponse(
                        lotId,
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000"),
                        new BigDecimal("20.000"),
                        CherryLotStatus.AVAILABLE,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(cherryLotService.create(any()))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/cherry-lots/" + lotId))
                .andExpect(jsonPath("$.lotCode")
                        .value("CH-2026-001"))
                .andExpect(jsonPath("$.status")
                        .value("AVAILABLE"))
                .andExpect(jsonPath("$.initialWeightKg")
                        .value(20.000));
    }

    @Test
    void shouldRejectMissingPurchaseId() throws Exception {

        String request = """
                {
                    "lotCode": "CH-2026-001",
                    "initialWeightKg": 20.000
                }
                """;

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldPassAnEmptyLotCodeToTheServiceToBeGenerated() throws Exception {

        UUID purchaseId = UUID.randomUUID();
        UUID lotId = UUID.randomUUID();
        when(cherryLotService.create(any())).thenReturn(new CherryLotResponse(lotId, purchaseId, "CH-2026-0001",
                new BigDecimal("20.000"), new BigDecimal("20.000"), CherryLotStatus.AVAILABLE, OffsetDateTime.now(), OffsetDateTime.now()));

        String request = """
                {
                    "purchaseId": "%s",
                    "lotCode": "",
                    "initialWeightKg": 20.000
                }
                """.formatted(purchaseId);

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lotCode").value("CH-2026-0001"));

        verify(cherryLotService).create(argThat(sent -> sent.lotCode().isEmpty()));
    }

    @Test
    void shouldRejectInvalidWeight() throws Exception {

        String request = """
                {
                    "purchaseId": "%s",
                    "lotCode": "CH-2026-001",
                    "initialWeightKg": 0
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundWhenPurchaseDoesNotExist() throws Exception {

        UUID purchaseId = UUID.randomUUID();

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        when(cherryLotService.create(any()))
                .thenThrow(new ResourceNotFoundException(
                        "Purchase not found with id: " + purchaseId
                ));

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnConflictForDuplicateLotCode() throws Exception {

        CreateCherryLotRequest request =
                new CreateCherryLotRequest(
                        UUID.randomUUID(),
                        "CH-2026-001",
                        new BigDecimal("20.000")
                );

        when(cherryLotService.create(any()))
                .thenThrow(new DuplicateResourceException(
                        "Cherry lot with code 'CH-2026-001' already exists"
                ));

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isConflict());
    }

    @Test
    void shouldFindCherryLotById() throws Exception {

        UUID lotId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();

        CherryLotResponse response =
                new CherryLotResponse(
                        lotId,
                        purchaseId,
                        "CH-2026-001",
                        new BigDecimal("20.000"),
                        new BigDecimal("20.000"),
                        CherryLotStatus.AVAILABLE,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(cherryLotService.findById(lotId))
                .thenReturn(response);

        mockMvc.perform(
                        get("/api/v1/cherry-lots/{id}", lotId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(lotId.toString()))
                .andExpect(jsonPath("$.lotCode")
                        .value("CH-2026-001"));
    }

    @Test
    void shouldReturnNotFoundWhenCherryLotDoesNotExist()
            throws Exception {

        UUID lotId = UUID.randomUUID();

        when(cherryLotService.findById(lotId))
                .thenThrow(new ResourceNotFoundException(
                        "Cherry lot not found with id: " + lotId
                ));

        mockMvc.perform(
                        get("/api/v1/cherry-lots/{id}", lotId)
                )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldFindAllCherryLots() throws Exception {

        CherryLotResponse response =
                new CherryLotResponse(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "CH-2026-001",
                        new BigDecimal("20.000"),
                        new BigDecimal("20.000"),
                        CherryLotStatus.AVAILABLE,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                );

        when(cherryLotService.findAll(any(PageQuery.class), isNull()))
                .thenReturn(page(response));

        mockMvc.perform(
                        get("/api/v1/cherry-lots")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].lotCode")
                        .value("CH-2026-001"));
    }

    @Test
    void shouldPassStatusFilterToService() throws Exception {
        mockMvc.perform(get("/api/v1/cherry-lots").param("status", "AVAILABLE"));

        verify(cherryLotService).findAll(any(PageQuery.class), eq(CherryLotStatus.AVAILABLE));
    }

    @Test
    void shouldReturn400ForUnknownStatusFilter() throws Exception {
        mockMvc.perform(get("/api/v1/cherry-lots").param("status", "RESERVED"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cherryLotService);
    }

    @Test
    void shouldRejectLotCodeLongerThanColumnLength() throws Exception {

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cherryLotJson("C".repeat(51), "20.000"))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("lotCode: Lot code must not exceed 50 characters"));

        verifyNoInteractions(cherryLotService);
    }

    @Test
    void shouldRejectInitialWeightWithMoreThanThreeDecimals() throws Exception {

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cherryLotJson("CH-2026-001", "20.0005"))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "initialWeightKg: Initial weight must have at most 12 integer digits and 3 decimal places"));

        verifyNoInteractions(cherryLotService);
    }

    @Test
    void shouldPassLotCodeAndWeightAtColumnLimitToService() throws Exception {

        String lotCode = "C".repeat(50);
        when(cherryLotService.create(any()))
                .thenReturn(new CherryLotResponse(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        lotCode,
                        new BigDecimal("999999999999.999"),
                        new BigDecimal("999999999999.999"),
                        CherryLotStatus.AVAILABLE,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                ));

        mockMvc.perform(
                        post("/api/v1/cherry-lots")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cherryLotJson(lotCode, "999999999999.999"))
                )
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateCherryLotRequest> captor = ArgumentCaptor.forClass(CreateCherryLotRequest.class);
        verify(cherryLotService).create(captor.capture());
        assertThat(captor.getValue().lotCode()).isEqualTo(lotCode);
        assertThat(captor.getValue().initialWeightKg()).isEqualByComparingTo("999999999999.999");
    }

    private String cherryLotJson(String lotCode, String initialWeightKg) {
        return """
                {
                    "purchaseId": "%s",
                    "lotCode": "%s",
                    "initialWeightKg": %s
                }
                """.formatted(UUID.randomUUID(), lotCode, initialWeightKg);
    }
}
