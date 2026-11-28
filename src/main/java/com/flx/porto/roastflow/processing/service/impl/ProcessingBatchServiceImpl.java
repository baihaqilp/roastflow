package com.flx.porto.roastflow.processing.service.impl;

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
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ProcessingBatchServiceImpl implements ProcessingBatchService {

    private final ProcessingBatchRepository processingBatchRepository;
    private final CherryLotService cherryLotService;
    private final GreenBeanLotService greenBeanLotService;
    private final InventoryService inventoryService;

    public ProcessingBatchServiceImpl(
            ProcessingBatchRepository processingBatchRepository,
            CherryLotService cherryLotService,
            GreenBeanLotService greenBeanLotService,
            InventoryService inventoryService
    ) {
        this.processingBatchRepository = processingBatchRepository;
        this.cherryLotService = cherryLotService;
        this.greenBeanLotService = greenBeanLotService;
        this.inventoryService = inventoryService;
    }

    @Transactional
    @Override
    public ProcessingBatchResponse create(CreateProcessingBatchRequest request) {

        if (processingBatchRepository.existsByBatchCodeIgnoreCase(
                request.batchCode())) {

            throw new DuplicateResourceException(
                    "Processing batch already exists: "
                            + request.batchCode());
        }

        CherryLot cherryLot = cherryLotService.consumeForProcessing(
                request.cherryLotId(),
                request.inputWeightKg(),
                request.startDate()
        );

        ProcessingBatch batch = new ProcessingBatch(
                cherryLot,
                request.batchCode(),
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
    public List<ProcessingBatchResponse> findAll() {

        return processingBatchRepository.findAll()
                .stream()
                .map(ProcessingBatchResponse::from)
                .toList();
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

        ProcessingBatch saved =
                processingBatchRepository.save(batch);

        return ProcessingBatchResponse.from(saved);
    }

    @Override
    public ProcessingBatchResponse startDrying(UUID id, LocalDate dryingStartDate) {

        ProcessingBatch batch = processingBatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        batch.startDrying(dryingStartDate);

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
}