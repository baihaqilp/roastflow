package com.flx.porto.roastflow.roasting.service.impl;

import com.flx.porto.roastflow.roasting.model.dto.RoastedLotCostInput;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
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

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RoastingBatchServiceImpl implements RoastingBatchService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("roastDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final RoastingBatchRepository roastingBatchRepository;
    private final RoastedCoffeeLotRepository roastedCoffeeLotRepository;
    private final GreenBeanLotService greenBeanLotService;
    private final InventoryService inventoryService;
    private final CodeFormatService codeFormatService;

    public RoastingBatchServiceImpl(
            RoastingBatchRepository roastingBatchRepository,
            RoastedCoffeeLotRepository roastedCoffeeLotRepository,
            GreenBeanLotService greenBeanLotService,
            InventoryService inventoryService,
            CodeFormatService codeFormatService
    ) {
        this.codeFormatService = codeFormatService;
        this.roastingBatchRepository = roastingBatchRepository;
        this.roastedCoffeeLotRepository = roastedCoffeeLotRepository;
        this.greenBeanLotService = greenBeanLotService;
        this.inventoryService = inventoryService;
    }

    // Green bean out, roasting batch, roasted lot and both ledger entries commit or roll back together.
    @Override
    public RoastingBatchResponse create(CreateRoastingBatchRequest request) {

        String manualCode = request.batchCode() == null ? "" : request.batchCode().trim();
        if (!manualCode.isEmpty() && roastingBatchRepository.existsByBatchCodeIgnoreCase(manualCode)) {
            throw new DuplicateResourceException("Roasting batch already exists: " + manualCode);
        }

        GreenBeanLot greenBeanLot = greenBeanLotService.consumeForRoasting(
                request.greenBeanLotId(),
                request.inputWeightKg(),
                request.roastDate()
        );

        String batchCode = manualCode.isEmpty()
                ? codeFormatService.generate(CodeType.ROASTING_BATCH, request.roastDate(), Map.of(),
                        roastingBatchRepository::existsByBatchCodeIgnoreCase)
                : manualCode;

        RoastingBatch batch = roastingBatchRepository.save(new RoastingBatch(
                batchCode,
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
    public PageResponse<RoastingBatchResponse> findAll(PageQuery query) {
        Page<RoastingBatch> batches = roastingBatchRepository.findAll(query.toPageable(LIST_ORDER));
        Map<UUID, RoastedCoffeeLot> roastedLots = roastedLotsOf(batches.getContent());
        return PageResponse.of(batches, batch -> RoastingBatchResponse.from(batch, roastedLotOf(batch, roastedLots.get(batch.getId()))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoastingBatchResponse> findByGreenBeanLotIds(Collection<UUID> greenBeanLotIds) {
        if (greenBeanLotIds.isEmpty()) {
            return List.of();
        }
        List<RoastingBatch> batches = roastingBatchRepository.findByGreenBeanLotIdInOrderByRoastDateAscCreatedAtAscIdAsc(greenBeanLotIds);
        Map<UUID, RoastedCoffeeLot> roastedLots = roastedLotsOf(batches);
        return batches.stream()
                .map(batch -> RoastingBatchResponse.from(batch, roastedLotOf(batch, roastedLots.get(batch.getId()))))
                .toList();
    }

    // One query for all roasted lots of these batches instead of one per batch.
    private Map<UUID, RoastedCoffeeLot> roastedLotsOf(List<RoastingBatch> batches) {
        if (batches.isEmpty()) {
            return Map.of();
        }
        return roastedCoffeeLotRepository.findByRoastingBatchIdIn(batches.stream().map(RoastingBatch::getId).toList()).stream()
                .collect(Collectors.toMap(lot -> lot.getRoastingBatch().getId(), Function.identity()));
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
        return RoastingBatchResponse.from(batch,
                roastedLotOf(batch, roastedCoffeeLotRepository.findByRoastingBatchId(batch.getId()).orElse(null)));
    }

    // Both rows are written in one transaction, so a batch without its lot is a bug, not a client error.
    private static RoastedCoffeeLot roastedLotOf(RoastingBatch batch, RoastedCoffeeLot roastedLot) {
        if (roastedLot == null) {
            throw new IllegalStateException("Roasting batch has no roasted lot: " + batch.getId());
        }
        return roastedLot;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoastedLotCostInput> findCostInputs() {
        return roastedCoffeeLotRepository.findAllWithBatch().stream().map(RoastedLotCostInput::from).toList();
    }
}
