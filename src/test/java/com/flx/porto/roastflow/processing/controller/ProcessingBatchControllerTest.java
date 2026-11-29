package com.flx.porto.roastflow.processing.controller;

import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.dto.ProcessingStepResponse;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.model.dto.CancelProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.GlobalExceptionHandler;
import com.flx.porto.roastflow.common.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProcessingBatchController.class)
// Security rules are tested with real tokens in SecurityIntegrationTest; this slice covers MVC mapping and validation.
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ProcessingBatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProcessingBatchService processingBatchService;

    // The literal path must win over /{id}; otherwise "methods" would fail UUID conversion with 400.
    @Test
    void shouldListStepsBeforeDryingPerMethod() throws Exception {
        mockMvc.perform(get("/api/v1/processing-batches/methods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.method == 'WASHED')].stepsBeforeDrying[*]")
                        .value(org.hamcrest.Matchers.contains("DEPULPING", "SORTING", "WASHING", "SOAKING")))
                .andExpect(jsonPath("$[?(@.method == 'NATURAL')].stepsBeforeDrying[*]")
                        .value(org.hamcrest.Matchers.contains("SORTING")));
    }

    @Test
    void shouldStartProcessing() throws Exception {
        UUID id = UUID.randomUUID();

        ProcessingBatchResponse response = new ProcessingBatchResponse(
                id,
                UUID.randomUUID(),
                "PB-2026-001",
                ProcessingMethod.NATURAL,
                new BigDecimal("20.000"),
                LocalDate.of(2026, 10, 1),
                null,
                null,
                null,
                ProcessingStatus.PROCESSING,
                        null,
                        null,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );

        when(processingBatchService.startProcessing(id))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start", id)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.batchCode").value("PB-2026-001"))
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    void shouldStartDrying() throws Exception {
        UUID id = UUID.randomUUID();

        ProcessingBatchResponse response = new ProcessingBatchResponse(
                id,
                UUID.randomUUID(),
                "PB-2026-001",
                ProcessingMethod.NATURAL,
                new BigDecimal("20.000"),
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 2),
                null,
                null,
                ProcessingStatus.DRYING,
                        null,
                        null,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );

        when(processingBatchService.startDrying(id, LocalDate.of(2026, 10, 2)))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start-drying", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "dryingStartDate": "2026-10-02"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("DRYING"))
                .andExpect(jsonPath("$.dryingStartDate").value("2026-10-02"));
    }

    @Test
    void shouldRejectStartDryingWithoutRequestBody() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start-drying", id)
                                .contentType(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldRejectStartDryingWhenDryingStartDateIsMissing() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start-drying", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn422WhenDryingStartsBeforeProcessingStartDate() throws Exception {
        UUID id = UUID.randomUUID();

        when(processingBatchService.startDrying(id, LocalDate.of(2026, 9, 30)))
                .thenThrow(new BusinessRuleViolationException(
                        "Drying start date cannot be before processing start date"));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start-drying", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "dryingStartDate": "2026-09-30"
                                        }
                                        """)
                )
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message")
                        .value("Drying start date cannot be before processing start date"));
    }

    @Test
    void shouldCompleteProcessing() throws Exception {
        UUID id = UUID.randomUUID();

        ProcessingBatchResponse response = new ProcessingBatchResponse(
                id,
                UUID.randomUUID(),
                "PB-2026-001",
                ProcessingMethod.NATURAL,
                new BigDecimal("20.000"),
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 2),
                LocalDate.of(2026, 10, 25),
                new BigDecimal("4.000"),
                ProcessingStatus.COMPLETED,
                        null,
                        null,
                OffsetDateTime.now(),
                OffsetDateTime.now()
        );

        when(processingBatchService.complete(
                org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(CompleteProcessingBatchRequest.class)
        )).thenReturn(response);

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "outputGreenBeanKg": 4.000,
                                          "dryingEndDate": "2026-10-25",
                                          "hullingDate": "2026-10-27",
                                          "greenBeanLotCode": "GB-2026-0001"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.outputGreenBeanKg").value(4.000))
                .andExpect(jsonPath("$.dryingEndDate").value("2026-10-25"));
    }

    @Test
    void shouldRejectCompleteRequestWhenOutputWeightIsMissing() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "dryingEndDate": "2026-10-25"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectCompleteRequestWhenDryingEndDateIsMissing() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "outputGreenBeanKg": 4.000
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectCompleteRequestWhenHullingDateIsMissing() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "outputGreenBeanKg": 4.000,
                                          "dryingEndDate": "2026-10-25",
                                          "greenBeanLotCode": "GB-2026-0001"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldPassABlankGreenBeanLotCodeToTheServiceToBeGenerated() throws Exception {
        UUID id = UUID.randomUUID();
        when(processingBatchService.complete(
                org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(CompleteProcessingBatchRequest.class)
        )).thenReturn(new ProcessingBatchResponse(id, UUID.randomUUID(), "PB-2026-0001", ProcessingMethod.NATURAL,
                new BigDecimal("20.000"), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 25),
                new BigDecimal("4.000"), ProcessingStatus.COMPLETED, null, null, OffsetDateTime.now(), OffsetDateTime.now()));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "outputGreenBeanKg": 4.000,
                                          "dryingEndDate": "2026-10-25",
                                          "hullingDate": "2026-10-27",
                                          "greenBeanLotCode": " "
                                        }
                                        """)
                )
                .andExpect(status().isOk());

        org.mockito.Mockito.verify(processingBatchService).complete(org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.argThat(sent -> sent.greenBeanLotCode().isBlank()));
    }

    @Test
    void shouldReturn422WhenCompleteViolatesBusinessRule() throws Exception {
        UUID id = UUID.randomUUID();

        when(processingBatchService.complete(
                org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(CompleteProcessingBatchRequest.class)
        )).thenThrow(new BusinessRuleViolationException(
                "Hulling date cannot be before drying end date"));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "outputGreenBeanKg": 4.000,
                                          "dryingEndDate": "2026-10-25",
                                          "hullingDate": "2026-10-20",
                                          "greenBeanLotCode": "GB-2026-0001"
                                        }
                                        """)
                )
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Hulling date cannot be before drying end date"))
                .andExpect(jsonPath("$.path").value("/api/v1/processing-batches/" + id + "/complete"));
    }

    @Test
    void shouldReturn409WhenStartingBatchThatIsNotPlanned() throws Exception {
        UUID id = UUID.randomUUID();

        when(processingBatchService.startProcessing(id))
                .thenThrow(new InvalidStateTransitionException(
                        "Processing batch can only start from PLANNED status"));

        mockMvc.perform(post("/api/v1/processing-batches/{id}/start", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Processing batch can only start from PLANNED status"));
    }

    @Test
    void shouldReturn400WhenRequestBodyIsMalformed() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "outputGreenBeanKg": 4.000, "dryingEndDate": "25-10-2026" }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"));
    }

    @Test
    void shouldReturn400WhenPathIdIsNotUuid() throws Exception {
        mockMvc.perform(post("/api/v1/processing-batches/{id}/start", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'id'"));
    }

    @Test
    void shouldReturn405WhenHttpMethodIsNotSupported() throws Exception {
        mockMvc.perform(delete("/api/v1/processing-batches"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void shouldReturn400WhenBatchCodeIsLongerThanColumnLength() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createBatchJson("P".repeat(51), "20.000"))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("batchCode: Batch code must not exceed 50 characters"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenInputWeightHasMoreThanThreeDecimals() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createBatchJson("PB-2026-001", "20.0005"))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "inputWeightKg: Input weight must have at most 12 integer digits and 3 decimal places"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldPassBatchCodeAndWeightAtColumnLimitToService() throws Exception {
        String batchCode = "P".repeat(50);
        when(processingBatchService.create(org.mockito.ArgumentMatchers.any(CreateProcessingBatchRequest.class)))
                .thenReturn(new ProcessingBatchResponse(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        batchCode,
                        ProcessingMethod.NATURAL,
                        new BigDecimal("999999999999.999"),
                        LocalDate.of(2026, 10, 1),
                        null,
                        null,
                        null,
                        ProcessingStatus.PLANNED,
                        null,
                        null,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                ));

        mockMvc.perform(
                        post("/api/v1/processing-batches")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createBatchJson(batchCode, "999999999999.999"))
                )
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateProcessingBatchRequest> captor =
                ArgumentCaptor.forClass(CreateProcessingBatchRequest.class);
        verify(processingBatchService).create(captor.capture());
        assertThat(captor.getValue().batchCode()).isEqualTo(batchCode);
        assertThat(captor.getValue().inputWeightKg()).isEqualByComparingTo("999999999999.999");
    }

    @Test
    void shouldReturn400WhenOutputWeightHasMoreThanThreeDecimals() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(completeBatchJson("4.0005", "GB-2026-0001"))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "outputGreenBeanKg: Output green bean weight must have at most 12 integer digits and 3 decimal places"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenGreenBeanLotCodeIsLongerThanColumnLength() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(completeBatchJson("4.000", "G".repeat(51)))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "greenBeanLotCode: Green bean lot code must not exceed 50 characters"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenDryingStartDateIsInTheFuture() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/start-drying", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"dryingStartDate\": \"%s\" }".formatted(LocalDate.now().plusDays(1)))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("dryingStartDate: Drying start date cannot be in the future"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenDryingEndDateIsInTheFuture() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(completeBatchJson("4.000", "GB-2026-0001").replace("2026-10-25", tomorrow))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("dryingEndDate: Drying end date cannot be in the future"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenHullingDateIsInTheFuture() throws Exception {
        String tomorrow = LocalDate.now().plusDays(1).toString();

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/complete", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(completeBatchJson("4.000", "GB-2026-0001").replace("2026-10-27", tomorrow))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("hullingDate: Hulling date cannot be in the future"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldAcceptPlannedBatchWithFutureStartDate() throws Exception {
        LocalDate nextWeek = LocalDate.now().plusDays(7);
        when(processingBatchService.create(org.mockito.ArgumentMatchers.any(CreateProcessingBatchRequest.class)))
                .thenReturn(new ProcessingBatchResponse(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "PB-2026-PLAN",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        nextWeek,
                        null,
                        null,
                        null,
                        ProcessingStatus.PLANNED,
                        null,
                        null,
                        OffsetDateTime.now(),
                        OffsetDateTime.now()
                ));

        mockMvc.perform(
                        post("/api/v1/processing-batches")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createBatchJson("PB-2026-PLAN", "20.000").replace("2026-10-01", nextWeek.toString()))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startDate").value(nextWeek.toString()));
    }

    @Test
    void shouldRecordProcessingStep() throws Exception {
        UUID id = UUID.randomUUID();
        when(processingBatchService.recordStep(org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(RecordProcessingStepRequest.class)))
                .thenReturn(new ProcessingStepResponse(UUID.randomUUID(), id, ProcessingStepType.SORTING, 1,
                        LocalDate.of(2026, 10, 2), null, new BigDecimal("18.500"), "Floaters removed", OffsetDateTime.now()));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/steps", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "stepType": "SORTING", "startDate": "2026-10-02",
                                          "weightKg": 18.500, "notes": "Floaters removed" }
                                        """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stepType").value("SORTING"))
                .andExpect(jsonPath("$.sequenceNo").value(1))
                .andExpect(jsonPath("$.notes").value("Floaters removed"));
    }

    @Test
    void shouldReturn400WhenStepTypeIsMissing() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/steps", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"startDate\": \"2026-10-02\" }")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("stepType: Step type is required"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn400WhenStepNotesAreTooLong() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/steps", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"stepType\": \"SORTING\", \"startDate\": \"2026-10-02\", \"notes\": \"%s\" }"
                                        .formatted("n".repeat(501)))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("notes: Notes must not exceed 500 characters"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn422WhenStepIsOutOfOrder() throws Exception {
        UUID id = UUID.randomUUID();
        when(processingBatchService.recordStep(org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(RecordProcessingStepRequest.class)))
                .thenThrow(new BusinessRuleViolationException("Next WASHED step must be DEPULPING, not SORTING"));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/steps", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"stepType\": \"SORTING\", \"startDate\": \"2026-10-02\" }")
                )
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Next WASHED step must be DEPULPING, not SORTING"));
    }

    @Test
    void shouldReturn400WhenCancellationReasonIsMissing() throws Exception {
        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/cancel", UUID.randomUUID())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"canceledDate\": \"2026-10-05\" }")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("reason: Cancellation reason is required"));

        verifyNoInteractions(processingBatchService);
    }

    @Test
    void shouldReturn409WhenCancelingDryingBatch() throws Exception {
        UUID id = UUID.randomUUID();
        when(processingBatchService.cancel(org.mockito.ArgumentMatchers.eq(id),
                org.mockito.ArgumentMatchers.any(CancelProcessingBatchRequest.class)))
                .thenThrow(new InvalidStateTransitionException("Only PLANNED or PROCESSING batches can be canceled"));

        mockMvc.perform(
                        post("/api/v1/processing-batches/{id}/cancel", id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{ \"canceledDate\": \"2026-10-05\", \"reason\": \"Rain\" }")
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only PLANNED or PROCESSING batches can be canceled"));
    }

    private String createBatchJson(String batchCode, String inputWeightKg) {
        return """
                {
                  "cherryLotId": "%s",
                  "batchCode": "%s",
                  "processingMethod": "NATURAL",
                  "inputWeightKg": %s,
                  "startDate": "2026-10-01"
                }
                """.formatted(UUID.randomUUID(), batchCode, inputWeightKg);
    }

    private String completeBatchJson(String outputGreenBeanKg, String greenBeanLotCode) {
        return """
                {
                  "outputGreenBeanKg": %s,
                  "dryingEndDate": "2026-10-25",
                  "hullingDate": "2026-10-27",
                  "greenBeanLotCode": "%s"
                }
                """.formatted(outputGreenBeanKg, greenBeanLotCode);
    }
}
