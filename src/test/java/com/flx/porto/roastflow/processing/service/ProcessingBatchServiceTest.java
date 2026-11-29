package com.flx.porto.roastflow.processing.service;

import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.processing.service.impl.ProcessingBatchServiceImpl;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.service.CherryLotService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.AuditorAware;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessingBatchServiceTest {

    @Mock
    private ProcessingBatchRepository processingBatchRepository;

    @Mock
    private CherryLotService cherryLotService;

    @Mock
    private GreenBeanLotService greenBeanLotService;

    @Mock
    private InventoryService inventoryService;

    @Mock
    private AuditorAware<UUID> auditorAware;

    @Mock
    private CodeFormatService codeFormatService;

    @InjectMocks
    private ProcessingBatchServiceImpl processingBatchService;

    private CherryLot cherryLot;

    @BeforeEach
    void setUp() {
        cherryLot = org.mockito.Mockito.mock(CherryLot.class);
    }

    @Test
    void shouldGenerateTheBatchCodeFromTheStartDateAndMethodWhenNoneIsTyped() {

        UUID cherryLotId = UUID.randomUUID();
        when(cherryLot.getId()).thenReturn(cherryLotId);
        when(cherryLotService.consumeForProcessing(eq(cherryLotId), any(BigDecimal.class), eq(LocalDate.of(2025, 12, 30))))
                .thenReturn(cherryLot);
        when(codeFormatService.generate(eq(CodeType.PROCESSING_BATCH), eq(LocalDate.of(2025, 12, 30)),
                eq(java.util.Map.of("METHOD", "WAS")), any())).thenReturn("PB-2025-0042");
        when(processingBatchRepository.save(any(ProcessingBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProcessingBatchResponse response = processingBatchService.create(new CreateProcessingBatchRequest(
                cherryLotId, " ", ProcessingMethod.WASHED, new BigDecimal("20.000"), LocalDate.of(2025, 12, 30)));

        assertThat(response.batchCode()).isEqualTo("PB-2025-0042");
        verify(processingBatchRepository, never()).existsByBatchCodeIgnoreCase(any());
    }

    @Test
    void shouldCreateProcessingBatchSuccessfully() {

        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-001",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-001"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                eq(cherryLotId), any(BigDecimal.class), eq(LocalDate.of(2026, 10, 1))))
                .thenReturn(cherryLot);

        ProcessingBatch savedBatch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-001",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository.save(any(ProcessingBatch.class)))
                .thenReturn(savedBatch);

        ProcessingBatchResponse response =
                processingBatchService.create(request);

        assertThat(response).isNotNull();
        assertThat(response.batchCode())
                .isEqualTo("PB-2026-001");

        assertThat(response.processingMethod())
                .isEqualTo(ProcessingMethod.NATURAL);

        assertThat(response.inputWeightKg())
                .isEqualByComparingTo("20.000");

        verify(processingBatchRepository)
                .existsByBatchCodeIgnoreCase("PB-2026-001");

        verify(cherryLotService)
                .consumeForProcessing(cherryLotId, new BigDecimal("20.000"), LocalDate.of(2026, 10, 1));

        verify(processingBatchRepository)
                .save(any(ProcessingBatch.class));

        verify(inventoryService).record(
                eq(cherryLotId),
                eq(InventoryLotType.CHERRY),
                eq(InventoryTransactionType.OUT_PROCESSING),
                eq(new BigDecimal("20.000")),
                eq("PROCESSING_BATCH"),
                any()
        );
    }

    @Test
    void shouldRejectDuplicateBatchCode() {

        UUID cherryLotId = UUID.randomUUID();

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-001",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-001"))
                .thenReturn(true);

        assertThatThrownBy(
                () -> processingBatchService.create(request)
        )
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("PB-2026-001");

        verifyNoInteractions(cherryLotService, inventoryService);

        verify(processingBatchRepository, never())
                .save(any());
    }

    @Test
    void shouldRejectWhenCherryLotNotFound() {

        UUID cherryLotId = UUID.randomUUID();

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-002",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-002"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                cherryLotId, new BigDecimal("20.000"), LocalDate.of(2026, 10, 1)))
                .thenThrow(new ResourceNotFoundException(
                        "Cherry lot not found: " + cherryLotId));

        assertThatThrownBy(
                () -> processingBatchService.create(request)
        )
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(cherryLotId.toString());

        verify(processingBatchRepository, never())
                .save(any());

        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectInputWeightGreaterThanRemainingCherryWeight() {

        UUID cherryLotId = UUID.randomUUID();

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-003",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("60.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-003"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                cherryLotId, new BigDecimal("60.000"), LocalDate.of(2026, 10, 1)))
                .thenThrow(new BusinessRuleViolationException(
                        "Input weight exceeds remaining cherry lot weight"));

        assertThatThrownBy(
                () -> processingBatchService.create(request)
        )
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining(
                        "Input weight exceeds remaining cherry lot weight"
                );

        verify(processingBatchRepository, never())
                .save(any());

        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldFindProcessingBatchById() {

        UUID batchId = UUID.randomUUID();
        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        ProcessingBatch batch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-004",
                        ProcessingMethod.HONEY,
                        new BigDecimal("15.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository.findById(batchId))
                .thenReturn(Optional.of(batch));

        ProcessingBatchResponse response =
                processingBatchService.findById(batchId);

        assertThat(response).isNotNull();

        assertThat(response.cherryLotId())
                .isEqualTo(cherryLotId);

        assertThat(response.batchCode())
                .isEqualTo("PB-2026-004");

        assertThat(response.processingMethod())
                .isEqualTo(ProcessingMethod.HONEY);

        assertThat(response.inputWeightKg())
                .isEqualByComparingTo("15.000");
    }

    @Test
    void shouldThrowWhenProcessingBatchNotFound() {

        UUID batchId = UUID.randomUUID();

        when(processingBatchRepository.findById(batchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> processingBatchService.findById(batchId)
        )
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(batchId.toString());
    }

    @Test
    void shouldStartProcessing() {

        UUID batchId = UUID.randomUUID();
        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        ProcessingBatch batch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-005",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        when(processingBatchRepository.findById(batchId))
                .thenReturn(Optional.of(batch));

        when(processingBatchRepository.save(batch))
                .thenReturn(batch);

        ProcessingBatchResponse response =
                processingBatchService.startProcessing(batchId);

        assertThat(response).isNotNull();

        assertThat(response.cherryLotId())
                .isEqualTo(cherryLotId);

        assertThat(batch.getStatus())
                .isEqualTo(ProcessingStatus.PROCESSING);

        verify(processingBatchRepository)
                .findById(batchId);

        verify(processingBatchRepository)
                .save(batch);
    }

    @Test
    void shouldStartDrying() {

        UUID batchId = UUID.randomUUID();
        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        ProcessingBatch batch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-006",
                        ProcessingMethod.HONEY,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        batch.startProcessing();
        batch.recordStep(ProcessingStepType.DEPULPING, LocalDate.of(2026, 10, 1), null, null, null);
        batch.recordStep(ProcessingStepType.SORTING, LocalDate.of(2026, 10, 2), null, null, null);

        when(processingBatchRepository.findByIdForUpdate(batchId))
                .thenReturn(Optional.of(batch));

        when(processingBatchRepository.save(batch))
                .thenReturn(batch);

        ProcessingBatchResponse response =
                processingBatchService.startDrying(batchId, LocalDate.of(2026, 10, 4));

        assertThat(response).isNotNull();

        assertThat(response.cherryLotId())
                .isEqualTo(cherryLotId);

        assertThat(batch.getStatus())
                .isEqualTo(ProcessingStatus.DRYING);

        assertThat(batch.getDryingStartDate())
                .isEqualTo(LocalDate.of(2026, 10, 4));

        verify(processingBatchRepository)
                .findByIdForUpdate(batchId);

        verify(processingBatchRepository)
                .save(batch);
    }

    @Test
    void shouldCompleteProcessing() {

        UUID batchId = UUID.randomUUID();
        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        ProcessingBatch batch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-007",
                        ProcessingMethod.WASHED,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        batch.startProcessing();

        batch.getProcessingMethod().stepsBeforeDrying()
                .forEach(step -> batch.recordStep(step, batch.getStartDate(), null, null, null));
        batch.startDrying(
                LocalDate.of(2026, 10, 5)
        );

        UUID greenBeanLotId = UUID.randomUUID();
        GreenBeanLot savedLot = org.mockito.Mockito.mock(GreenBeanLot.class);
        when(savedLot.getId()).thenReturn(greenBeanLotId);
        when(savedLot.getInitialWeightKg()).thenReturn(new BigDecimal("4.000"));

        when(processingBatchRepository.findByIdForUpdate(batchId))
                .thenReturn(Optional.of(batch));

        when(processingBatchRepository.save(batch))
                .thenReturn(batch);

        when(greenBeanLotService.createFromProcessingBatch(
                batch, "GB-2026-0007", LocalDate.of(2026, 10, 27)))
                .thenReturn(savedLot);

        CompleteProcessingBatchRequest request =
                new CompleteProcessingBatchRequest(
                        new BigDecimal("4.000"),
                        LocalDate.of(2026, 10, 25),
                        LocalDate.of(2026, 10, 27),
                        "GB-2026-0007"
                );

        ProcessingBatchResponse response =
                processingBatchService.complete(
                        batchId,
                        request
                );

        assertThat(response.cherryLotId())
                .isEqualTo(cherryLotId);

        assertThat(batch.getStatus())
                .isEqualTo(ProcessingStatus.COMPLETED);

        assertThat(batch.getOutputGreenBeanKg())
                .isEqualByComparingTo("4.000");

        assertThat(batch.getDryingEndDate())
                .isEqualTo(LocalDate.of(2026, 10, 25));

        verify(inventoryService).record(
                greenBeanLotId,
                InventoryLotType.GREEN_BEAN,
                InventoryTransactionType.IN,
                new BigDecimal("4.000"),
                "PROCESSING_BATCH",
                batch.getId()
        );
    }

    @Test
    void shouldRejectCompleteWhenGreenBeanLotCodeAlreadyExists() {

        UUID batchId = UUID.randomUUID();

        ProcessingBatch batch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-008",
                        ProcessingMethod.WASHED,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 1)
                );

        batch.startProcessing();
        batch.getProcessingMethod().stepsBeforeDrying()
                .forEach(step -> batch.recordStep(step, batch.getStartDate(), null, null, null));
        batch.startDrying(LocalDate.of(2026, 10, 5));

        when(processingBatchRepository.findByIdForUpdate(batchId))
                .thenReturn(Optional.of(batch));

        when(processingBatchRepository.save(batch))
                .thenReturn(batch);

        when(greenBeanLotService.createFromProcessingBatch(
                batch, "GB-2026-0008", LocalDate.of(2026, 10, 27)))
                .thenThrow(new DuplicateResourceException(
                        "Green bean lot already exists: GB-2026-0008"));

        CompleteProcessingBatchRequest request =
                new CompleteProcessingBatchRequest(
                        new BigDecimal("4.000"),
                        LocalDate.of(2026, 10, 25),
                        LocalDate.of(2026, 10, 27),
                        "GB-2026-0008"
                );

        assertThatThrownBy(() -> processingBatchService.complete(batchId, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Green bean lot already exists: GB-2026-0008");

        verifyNoInteractions(inventoryService);
    }

    @Test
    void shouldRejectCompleteWhenProcessingBatchNotFound() {

        UUID batchId = UUID.randomUUID();

        when(processingBatchRepository.findByIdForUpdate(batchId))
                .thenReturn(Optional.empty());

        CompleteProcessingBatchRequest request =
                new CompleteProcessingBatchRequest(
                        new BigDecimal("4.000"),
                        LocalDate.of(2026, 10, 25),
                        LocalDate.of(2026, 10, 27),
                        "GB-2026-0009"
                );

        assertThatThrownBy(() -> processingBatchService.complete(batchId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Processing batch not found: " + batchId);

        verifyNoInteractions(greenBeanLotService, inventoryService);
    }

    @Test
    void shouldCreateProcessingBatchAndRecordInventoryTransaction() {

        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-010"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                eq(cherryLotId), any(BigDecimal.class), eq(LocalDate.of(2026, 10, 4))))
                .thenReturn(cherryLot);

        ProcessingBatch savedBatch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-010",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 4)
                );

        when(processingBatchRepository.save(any(ProcessingBatch.class)))
                .thenReturn(savedBatch);

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-010",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("20.000"),
                        LocalDate.of(2026, 10, 4)
                );

        ProcessingBatchResponse response =
                processingBatchService.create(request);

        assertThat(response).isNotNull();

        verify(cherryLotService)
                .consumeForProcessing(cherryLotId, new BigDecimal("20.000"), LocalDate.of(2026, 10, 4));

        verify(processingBatchRepository)
                .save(any(ProcessingBatch.class));

        verify(inventoryService).record(
                eq(cherryLotId),
                eq(InventoryLotType.CHERRY),
                eq(InventoryTransactionType.OUT_PROCESSING),
                eq(new BigDecimal("20.000")),
                eq("PROCESSING_BATCH"),
                any()
        );
    }

    @Test
    void shouldCreateCorrectInventoryTransaction() {

        UUID cherryLotId = UUID.randomUUID();

        when(cherryLot.getId())
                .thenReturn(cherryLotId);

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-011"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                eq(cherryLotId), any(BigDecimal.class), eq(LocalDate.of(2026, 10, 4))))
                .thenReturn(cherryLot);

        ProcessingBatch savedBatch =
                new ProcessingBatch(
                        cherryLot,
                        "PB-2026-011",
                        ProcessingMethod.HONEY,
                        new BigDecimal("15.000"),
                        LocalDate.of(2026, 10, 4)
                );

        when(processingBatchRepository.save(any(ProcessingBatch.class)))
                .thenReturn(savedBatch);

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-011",
                        ProcessingMethod.HONEY,
                        new BigDecimal("15.000"),
                        LocalDate.of(2026, 10, 4)
                );

        processingBatchService.create(request);

        verify(inventoryService).record(
                cherryLotId,
                InventoryLotType.CHERRY,
                InventoryTransactionType.OUT_PROCESSING,
                new BigDecimal("15.000"),
                "PROCESSING_BATCH",
                savedBatch.getId()
        );
    }

    @Test
    void shouldRejectWhenInputWeightExceedsRemainingCherryLot() {

        UUID cherryLotId = UUID.randomUUID();

        when(processingBatchRepository
                .existsByBatchCodeIgnoreCase("PB-2026-012"))
                .thenReturn(false);

        when(cherryLotService.consumeForProcessing(
                cherryLotId, new BigDecimal("60.000"), LocalDate.of(2026, 10, 4)))
                .thenThrow(new BusinessRuleViolationException(
                        "Input weight exceeds remaining cherry lot weight"));

        CreateProcessingBatchRequest request =
                new CreateProcessingBatchRequest(
                        cherryLotId,
                        "PB-2026-012",
                        ProcessingMethod.NATURAL,
                        new BigDecimal("60.000"),
                        LocalDate.of(2026, 10, 4)
                );

        assertThatThrownBy(
                () -> processingBatchService.create(request)
        )
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessage(
                        "Input weight exceeds remaining cherry lot weight"
                );

        verify(processingBatchRepository, never())
                .save(any());

        verifyNoInteractions(inventoryService);
    }
}