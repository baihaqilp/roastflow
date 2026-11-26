package com.flx.porto.roastflow.processing.service.impl;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.model.InventoryTransaction;
import com.flx.porto.roastflow.inventory.repository.InventoryTransactionRepository;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.processing.model.dto.CompleteProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.CreateProcessingBatchRequest;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.repository.ProcessingBatchRepository;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ProcessingBatchServiceImpl implements ProcessingBatchService {

    private final ProcessingBatchRepository processingBatchRepository;
    private final CherryLotRepository cherryLotRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;
    private final GreenBeanLotRepository greenBeanLotRepository;

    public ProcessingBatchServiceImpl(
            ProcessingBatchRepository processingBatchRepository,
            CherryLotRepository cherryLotRepository,
            InventoryTransactionRepository inventoryTransactionRepository,
            GreenBeanLotRepository greenBeanLotRepository
    ) {
        this.processingBatchRepository = processingBatchRepository;
        this.cherryLotRepository = cherryLotRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
        this.greenBeanLotRepository = greenBeanLotRepository;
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

        CherryLot cherryLot = cherryLotRepository
                .findByIdForUpdate(request.cherryLotId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cherry lot not found: "
                                        + request.cherryLotId()));

        if (request.inputWeightKg()
                .compareTo(cherryLot.getRemainingWeightKg()) > 0) {

            throw new BusinessRuleViolationException(
                    "Input weight exceeds remaining cherry lot weight");
        }

        ProcessingBatch batch = new ProcessingBatch(
                cherryLot,
                request.batchCode(),
                request.processingMethod(),
                request.inputWeightKg(),
                request.startDate()
        );

        ProcessingBatch savedBatch =
                processingBatchRepository.save(batch);

        cherryLot.decreaseRemainingWeight(
                request.inputWeightKg()
        );

        cherryLotRepository.save(cherryLot);

        InventoryTransaction transaction =
                new InventoryTransaction(
                        cherryLot.getId(),
                        InventoryLotType.CHERRY,
                        InventoryTransactionType.OUT_PROCESSING,
                        request.inputWeightKg(),
                        "PROCESSING_BATCH",
                        savedBatch.getId()
                );

        inventoryTransactionRepository.save(transaction);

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
    public ProcessingBatchResponse startDrying(UUID id) {

        ProcessingBatch batch = processingBatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Processing batch not found: " + id
                ));

        batch.startDrying(LocalDate.now());

        ProcessingBatch saved =
                processingBatchRepository.save(batch);

        return ProcessingBatchResponse.from(saved);
    }
    @Override
    public ProcessingBatchResponse complete(
            UUID id,
            CompleteProcessingBatchRequest request
    ) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(
                request.greenBeanLotCode())) {

            throw new DuplicateResourceException(
                    "Green bean lot already exists: "
                            + request.greenBeanLotCode());
        }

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

        GreenBeanLot greenBeanLot = greenBeanLotRepository.save(
                new GreenBeanLot(
                        saved,
                        request.greenBeanLotCode(),
                        request.hullingDate()
                )
        );

        inventoryTransactionRepository.save(
                new InventoryTransaction(
                        greenBeanLot.getId(),
                        InventoryLotType.GREEN_BEAN,
                        InventoryTransactionType.IN,
                        greenBeanLot.getInitialWeightKg(),
                        "PROCESSING_BATCH",
                        saved.getId()
                )
        );

        return ProcessingBatchResponse.from(saved);
    }
}