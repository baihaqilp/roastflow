package com.flx.porto.roastflow.processing.service.impl;

import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchCostInput;
import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.ProcessingStep;
import com.flx.porto.roastflow.processing.model.dto.CancelProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.model.dto.ProcessingStepResponse;
import com.flx.porto.roastflow.processing.model.dto.RecordProcessingStepRequest;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.processing.repository.ProcessingStepRepository;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Collection;
import java.util.UUID;

@Service
@Transactional
public class ProcessingBatchServiceImpl implements ProcessingBatchService {

    @Override
    @Transactional(readOnly = true)
    public List<ProcessingBatchResponse> findByCherryLotIds(Collection<UUID> cherryLotIds) {
        if (cherryLotIds.isEmpty()) {
            return List.of();
        }
        return processingBatchRepository.findByCherryLotIdInOrderByStartDateAscCreatedAtAscIdAsc(cherryLotIds).stream()
                .map(ProcessingBatchResponse::from)
                .toList();
    }

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("startDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final ProcessingBatchRepository processingBatchRepository;
    private final CherryLotService cherryLotService;
    private final GreenBeanLotService greenBeanLotService;
    private final InventoryService inventoryService;
    private final ProcessingStepRepository processingStepRepository;
    private final AuditorAware<UUID> auditorAware;
    private final CodeFormatService codeFormatService;

    public ProcessingBatchServiceImpl(
            ProcessingBatchRepository processingBatchRepository,
            CherryLotService cherryLotService,
            GreenBeanLotService greenBeanLotService,
            InventoryService inventoryService,
            ProcessingStepRepository processingStepRepository,
            AuditorAware<UUID> auditorAware,
            CodeFormatService codeFormatService
    ) {
        this.auditorAware = auditorAware;
        this.codeFormatService = codeFormatService;
        this.processingStepRepository = processingStepRepository;
        this.processingBatchRepository = processingBatchRepository;
        this.cherryLotService = cherryLotService;
        this.greenBeanLotService = greenBeanLotService;
        this.inventoryService = inventoryService;
    }

    @Transactional
    @Override
    public ProcessingBatchResponse create(CreateProcessingBatchRequest request) {

        String manualCode = request.batchCode() == null ? "" : request.batchCode().trim();
        if (!manualCode.isEmpty() && processingBatchRepository.existsByBatchCodeIgnoreCase(manualCode)) {
            throw new DuplicateResourceException("Processing batch already exists: " + manualCode);
        }

        CherryLot cherryLot = cherryLotService.consumeForProcessing(
                request.cherryLotId(),
                request.inputWeightKg(),
                request.startDate()
        );

        String batchCode = manualCode.isEmpty()
                ? codeFormatService.generate(CodeType.PROCESSING_BATCH, request.startDate(),
                        Map.of("METHOD", request.processingMethod().codeAbbreviation()),
                        processingBatchRepository::existsByBatchCodeIgnoreCase)
                : manualCode;

        ProcessingBatch batch = new ProcessingBatch(
                cherryLot,
                batchCode,
                request.processingMethod(),
                request.inputWeightKg(),
                request.startDate()
        );

        ProcessingBatch savedBatch =
                processingBatchRepository.save(batch);

        inventoryService.record(
                cherryLot.getId(),
                InventoryLotType.CHERRY,
                InventoryTransactionType.OUT_PROCESSING,
                request.inputWeightKg(),
                "PROCESSING_BATCH",
                savedBatch.getId()
        );

        return ProcessingBatchResponse.from(savedBatch);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProcessingBatchResponse> findAll(PageQuery query) {
        return PageResponse.of(processingBatchRepository.findAll(query.toPageable(LIST_ORDER)), ProcessingBatchResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ProcessingBatchResponse findById(UUID id) {

        ProcessingBatch processingBatch = processingBatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        return ProcessingBatchResponse.from(processingBatch);
    }

    @Override
    public ProcessingBatchResponse startProcessing(UUID id) {

        ProcessingBatch batch = processingBatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        batch.startProcessing();
        batch.recordTransitionActor(currentActor());

        ProcessingBatch saved =
                processingBatchRepository.save(batch);

        return ProcessingBatchResponse.from(saved);
    }

    @Override
    public ProcessingBatchResponse startDrying(UUID id, LocalDate dryingStartDate) {

        // Locked like recordStep: drying reads the recorded steps, which must not change underneath it.
        ProcessingBatch batch = processingBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        batch.startDrying(dryingStartDate);
        batch.recordTransitionActor(currentActor());

        ProcessingBatch saved =
                processingBatchRepository.save(batch);

        return ProcessingBatchResponse.from(saved);
    }
    @Override
    public ProcessingBatchResponse complete(
            UUID id,
            CompleteProcessingBatchRequest request
    ) {

        // Locked so two concurrent completes cannot both pass the DRYING status check.
        ProcessingBatch batch = processingBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        batch.complete(
                request.dryingEndDate(),
                request.outputGreenBeanKg()
        );
        batch.recordTransitionActor(currentActor());

        ProcessingBatch saved =
                processingBatchRepository.save(batch);

        GreenBeanLot greenBeanLot = greenBeanLotService.createFromProcessingBatch(
                saved,
                request.greenBeanLotCode(),
                request.hullingDate()
        );

        inventoryService.record(
                greenBeanLot.getId(),
                InventoryLotType.GREEN_BEAN,
                InventoryTransactionType.IN,
                greenBeanLot.getInitialWeightKg(),
                "PROCESSING_BATCH",
                saved.getId()
        );

        return ProcessingBatchResponse.from(saved);
    }

    @Override
    public ProcessingStepResponse recordStep(UUID id, RecordProcessingStepRequest request) {

        // Locked so two concurrent requests cannot both claim the same next position.
        ProcessingBatch batch = processingBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        ProcessingStep step = batch.recordStep(
                request.stepType(),
                request.startDate(),
                request.endDate(),
                request.weightKg(),
                request.notes()
        );

        return ProcessingStepResponse.from(processingStepRepository.save(step));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProcessingStepResponse> findSteps(UUID id) {

        if (!processingBatchRepository.existsById(id)) {
            throw new ResourceNotFoundException("Processing batch not found: " + id);
        }

        return processingStepRepository.findByProcessingBatchIdOrderBySequenceNo(id)
                .stream()
                .map(ProcessingStepResponse::from)
                .toList();
    }

    @Override
    public ProcessingBatchResponse cancel(UUID id, CancelProcessingBatchRequest request) {

        ProcessingBatch batch = processingBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        boolean returnsCherry = batch.cancel(request.canceledDate(), request.reason());
        batch.recordTransitionActor(currentActor());

        if (returnsCherry) {
            CherryLot cherryLot = cherryLotService.returnFromCanceledProcessing(
                    batch.getCherryLot().getId(),
                    batch.getInputWeightKg()
            );

            inventoryService.record(
                    cherryLot.getId(),
                    InventoryLotType.CHERRY,
                    InventoryTransactionType.IN,
                    batch.getInputWeightKg(),
                    "PROCESSING_BATCH_CANCELLATION",
                    batch.getId()
            );
        }

        return ProcessingBatchResponse.from(processingBatchRepository.save(batch));
    }

    private UUID currentActor() {
        return auditorAware.getCurrentAuditor().orElse(null);
    }

    // The cherry lot is read only as an id, which the lazy proxy holds without a query.
    @Override
    @Transactional(readOnly = true)
    public List<ProcessingBatchCostInput> findCostInputs() {
        return processingBatchRepository.findAll().stream().map(ProcessingBatchCostInput::from).toList();
    }
}
