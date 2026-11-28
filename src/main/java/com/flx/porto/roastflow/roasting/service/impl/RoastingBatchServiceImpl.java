package com.flx.porto.roastflow.roasting.service.impl;

import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;
import com.flx.porto.roastflow.roasting.model.RoastingBatch;
import com.flx.porto.roastflow.roasting.model.dto.CreateRoastingBatchRequest;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastingTraceabilityResponse;
import com.flx.porto.roastflow.roasting.repository.RoastedCoffeeLotRepository;
import com.flx.porto.roastflow.roasting.repository.RoastingBatchRepository;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RoastingBatchServiceImpl implements RoastingBatchService {

    private final RoastingBatchRepository roastingBatchRepository;
    private final RoastedCoffeeLotRepository roastedCoffeeLotRepository;
    private final GreenBeanLotService greenBeanLotService;
    private final InventoryService inventoryService;

    public RoastingBatchServiceImpl(
            RoastingBatchRepository roastingBatchRepository,
            RoastedCoffeeLotRepository roastedCoffeeLotRepository,
            GreenBeanLotService greenBeanLotService,
            InventoryService inventoryService
    ) {
        this.roastingBatchRepository = roastingBatchRepository;
        this.roastedCoffeeLotRepository = roastedCoffeeLotRepository;
        this.greenBeanLotService = greenBeanLotService;
        this.inventoryService = inventoryService;
    }

    // Green bean out, roasting batch, roasted lot and both ledger entries commit or roll back together.
    @Override
    public RoastingBatchResponse create(CreateRoastingBatchRequest request) {

        if (roastingBatchRepository.existsByBatchCodeIgnoreCase(request.batchCode())) {
            throw new DuplicateResourceException("Roasting batch already exists: " + request.batchCode());
        }

        GreenBeanLot greenBeanLot = greenBeanLotService.consumeForRoasting(
                request.greenBeanLotId(),
                request.inputWeightKg(),
                request.roastDate()
        );

        RoastingBatch batch = roastingBatchRepository.save(new RoastingBatch(
                request.batchCode(),
                greenBeanLot,
                request.roastDate(),
                request.inputWeightKg(),
                request.outputWeightKg(),
                request.roastLevel(),
                request.profileNotes()
        ));
        RoastedCoffeeLot roastedLot = roastedCoffeeLotRepository.save(new RoastedCoffeeLot(batch));

        inventoryService.record(greenBeanLot.getId(), InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_ROASTING,
                batch.getInputWeightKg(), "ROASTING_BATCH", batch.getId());
        inventoryService.record(roastedLot.getId(), InventoryLotType.ROASTED_COFFEE, InventoryTransactionType.IN,
                roastedLot.getInitialWeightKg(), "ROASTING_BATCH", batch.getId());

        return RoastingBatchResponse.from(batch, roastedLot);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoastingBatchResponse> findAll() {
        return roastingBatchRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoastingBatchResponse findById(UUID id) {
        return roastingBatchRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Roasting batch not found: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public RoastingTraceabilityResponse trace(UUID id) {
        RoastingBatch batch = roastingBatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Roasting batch not found: " + id));

        return new RoastingTraceabilityResponse(toResponse(batch), greenBeanLotService.trace(batch.getGreenBeanLot().getId()));
    }

    private RoastingBatchResponse toResponse(RoastingBatch batch) {
        RoastedCoffeeLot roastedLot = roastedCoffeeLotRepository.findByRoastingBatchId(batch.getId())
                .orElseThrow(() -> new IllegalStateException("Roasting batch has no roasted lot: " + batch.getId()));
        return RoastingBatchResponse.from(batch, roastedLot);
    }
}
