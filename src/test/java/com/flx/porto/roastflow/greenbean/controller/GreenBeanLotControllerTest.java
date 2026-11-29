package com.flx.porto.roastflow.greenbean.controller;

import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.inventory.common.AdjustmentReason;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import org.mockito.ArgumentCaptor;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.ArgumentMatchers.isNull;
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


    @SafeVarargs
    private static <T> PageResponse<T> page(T... items) {
        return new PageResponse<>(List.of(items), 0, 20, items.length, 1);
    }

    @Test
    void shouldFindAllGreenBeanLots() throws Exception {

        when(greenBeanLotService.findAll(any(PageQuery.class), isNull(), isNull())).thenReturn(page(
                response(UUID.randomUUID(), "GB-2026-0001"),
                response(UUID.randomUUID(), "GB-2026-0002")
        ));

        mockMvc.perform(get("/api/v1/green-bean-lots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].lotCode").value("GB-2026-0001"))
                .andExpect(jsonPath("$.content[1].lotCode").value("GB-2026-0002"));
    }

    @Test
    void shouldPassGradeAndStatusFiltersToService() throws Exception {
        when(greenBeanLotService.findAll(any(PageQuery.class), eq(GreenBeanGrade.GOOD), eq(GreenBeanLotStatus.AVAILABLE)))
                .thenReturn(page(response(UUID.randomUUID(), "GB-G-0001")));

        mockMvc.perform(get("/api/v1/green-bean-lots").param("grade", "GOOD").param("status", "AVAILABLE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].lotCode").value("GB-G-0001"));
    }

    @Test
    void shouldReturn400ForUnknownGradeFilter() throws Exception {
        mockMvc.perform(get("/api/v1/green-bean-lots").param("grade", "PREMIUM"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(greenBeanLotService);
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

    @Test
    void shouldSortLotAndReturnCreatedWithLocation() throws Exception {
        UUID lotId = UUID.randomUUID();
        UUID goodLotId = UUID.randomUUID();
        UUID defectLotId = UUID.randomUUID();
        when(greenBeanLotService.sort(eq(lotId), any(SortGreenBeanLotRequest.class))).thenReturn(new GreenBeanSortingResponse(
                UUID.randomUUID(), lotId, LocalDate.of(2026, 10, 15), new BigDecimal("10.000"), new BigDecimal("8.500"),
                new BigDecimal("1.200"), new BigDecimal("0.300"), goodLotId, defectLotId, null));

        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/sortings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sortedDate": "2026-10-15", "inputWeightKg": 10.000, "goodWeightKg": 8.500,
                                  "defectWeightKg": 1.200, "goodLotCode": "GB-G-001", "defectLotCode": "GB-D-001" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/green-bean-lots/" + lotId + "/sortings"))
                .andExpect(jsonPath("$.goodLotId").value(goodLotId.toString()))
                .andExpect(jsonPath("$.defectLotId").value(defectLotId.toString()))
                .andExpect(jsonPath("$.unaccountedWeightKg").value(0.300));

        ArgumentCaptor<SortGreenBeanLotRequest> request = ArgumentCaptor.forClass(SortGreenBeanLotRequest.class);
        verify(greenBeanLotService).sort(eq(lotId), request.capture());
        assertThat(request.getValue().goodWeightKg()).isEqualByComparingTo("8.500");
        assertThat(request.getValue().goodLotCode()).isEqualTo("GB-G-001");
        assertThat(request.getValue().defectLotCode()).isEqualTo("GB-D-001");
    }

    @Test
    void shouldReturn422WhenSortingBreaksBusinessRule() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.sort(eq(lotId), any(SortGreenBeanLotRequest.class)))
                .thenThrow(new BusinessRuleViolationException("GOOD and DEFECT weight exceed the sorted input weight"));

        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/sortings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sortedDate": "2026-10-15", "inputWeightKg": 10.000, "goodWeightKg": 9.000,
                                  "defectWeightKg": 2.000, "goodLotCode": "GB-G-001", "defectLotCode": "GB-D-001" }
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("GOOD and DEFECT weight exceed the sorted input weight"));
    }

    @Test
    void shouldListSortingsOfLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.findSortings(lotId)).thenReturn(List.of(new GreenBeanSortingResponse(
                UUID.randomUUID(), lotId, LocalDate.of(2026, 10, 15), new BigDecimal("10.000"), new BigDecimal("10.000"),
                BigDecimal.ZERO, BigDecimal.ZERO, UUID.randomUUID(), null, "Only GOOD")));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/sortings", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].sourceLotId").value(lotId.toString()))
                .andExpect(jsonPath("$[0].defectLotId").doesNotExist());
    }

    @Test
    void shouldDisposeDefectAndReturnCreatedWithLocation() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.dispose(eq(lotId), any(DisposeGreenBeanRequest.class))).thenReturn(new GreenBeanDispositionResponse(
                UUID.randomUUID(), lotId, DispositionType.SOLD, LocalDate.of(2026, 10, 20), new BigDecimal("1.000"),
                new BigDecimal("0.200"), "Sold to neighbour"));

        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/dispositions", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "dispositionType": "SOLD", "dispositionDate": "2026-10-20", "weightKg": 1.000,
                                  "notes": "Sold to neighbour" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/green-bean-lots/" + lotId + "/dispositions"))
                .andExpect(jsonPath("$.dispositionType").value("SOLD"))
                .andExpect(jsonPath("$.lotRemainingWeightKg").value(0.200));
    }

    @Test
    void shouldListDispositionsOfLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.findDispositions(lotId)).thenReturn(List.of(new GreenBeanDispositionResponse(
                UUID.randomUUID(), lotId, DispositionType.GIVEN_AWAY, LocalDate.of(2026, 10, 21), new BigDecimal("0.500"),
                BigDecimal.ZERO, "Neighbours")));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/dispositions", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dispositionType").value("GIVEN_AWAY"))
                .andExpect(jsonPath("$[0].notes").value("Neighbours"));
    }

    @Test
    void shouldReturn404WhenListingDispositionsOfUnknownLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.findDispositions(lotId)).thenThrow(new ResourceNotFoundException("Green bean lot not found: " + lotId));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/dispositions", lotId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRecordWeighingAndReturnCreatedWithLocation() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.recordWeighing(eq(lotId), any(RecordWeighingRequest.class))).thenReturn(new WeighingResponse(
                UUID.randomUUID(), lotId, LocalDate.of(2026, 10, 20), new BigDecimal("10.000"), new BigDecimal("9.600"),
                new BigDecimal("-0.400"), AdjustmentReason.MOISTURE_LOSS, null));

        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/weighings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-10-20", "measuredWeightKg": 9.600, "reason": "MOISTURE_LOSS" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/green-bean-lots/" + lotId + "/weighings"))
                .andExpect(jsonPath("$.differenceKg").value(-0.400))
                .andExpect(jsonPath("$.reason").value("MOISTURE_LOSS"));
    }

    @Test
    void shouldReturn422WhenWeighingBreaksBusinessRule() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.recordWeighing(eq(lotId), any(RecordWeighingRequest.class)))
                .thenThrow(new BusinessRuleViolationException("Measured weight cannot exceed the lot's initial weight"));

        mockMvc.perform(post("/api/v1/green-bean-lots/{id}/weighings", lotId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weighedDate": "2026-10-20", "measuredWeightKg": 99.000, "reason": "INPUT_ERROR" }
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Measured weight cannot exceed the lot's initial weight"));
    }

    @Test
    void shouldListWeighingsOfLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.findWeighings(lotId)).thenReturn(List.of(new WeighingResponse(
                UUID.randomUUID(), lotId, LocalDate.of(2026, 10, 20), new BigDecimal("10.000"), new BigDecimal("10.000"),
                BigDecimal.ZERO, AdjustmentReason.INPUT_ERROR, null)));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/weighings", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lotId").value(lotId.toString()));
    }

    @Test
    void shouldReturnTraceabilityOfLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.trace(lotId)).thenReturn(new GreenBeanTraceResponse(
                List.of(new GreenBeanTraceResponse.TracedLot(lotId, "GB-BUY-001", GreenBeanGrade.UNSORTED,
                        ProcessingMethod.WASHED, new BigDecimal("12.500"), LocalDate.of(2026, 9, 3), null, null)),
                new GreenBeanTraceResponse.TracedOrigin("PURCHASE", null, null, new GreenBeanTraceResponse.TracedPurchase(
                        UUID.randomUUID(), PurchaseCommodity.GREEN_BEAN, LocalDate.of(2026, 9, 1), "Pak Budi",
                        "Kebun Budi", "Banjarnegara", "Sigarar Utang", new BigDecimal("12.500")))));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/traceability", lotId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineage[0].lotCode").value("GB-BUY-001"))
                .andExpect(jsonPath("$.origin.sourceType").value("PURCHASE"))
                .andExpect(jsonPath("$.origin.processingBatch").doesNotExist())
                .andExpect(jsonPath("$.origin.purchase.supplierName").value("Pak Budi"));
    }

    @Test
    void shouldReturn404WhenTracingUnknownLot() throws Exception {
        UUID lotId = UUID.randomUUID();
        when(greenBeanLotService.trace(lotId)).thenThrow(new ResourceNotFoundException("Green bean lot not found: " + lotId));

        mockMvc.perform(get("/api/v1/green-bean-lots/{id}/traceability", lotId))
                .andExpect(status().isNotFound());
    }
}
