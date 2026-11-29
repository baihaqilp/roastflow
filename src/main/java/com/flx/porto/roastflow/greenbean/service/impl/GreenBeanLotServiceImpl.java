package com.flx.porto.roastflow.greenbean.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.GreenBeanDisposition;
import com.flx.porto.roastflow.greenbean.model.GreenBeanSorting;
import com.flx.porto.roastflow.greenbean.model.GreenBeanWeighing;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanWeighingRepository;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.inventory.service.StockAdjustment;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanDispositionRepository;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanSortingRepository;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Map;
import java.util.stream.Collectors;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanForwardTrace;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import java.util.UUID;

@Service
@Transactional
public class GreenBeanLotServiceImpl implements GreenBeanLotService {

    // Only UNSORTED lots can be sorted (GreenBeanLot.sort), so GOOD/DEFECT outputs are leaves: one sorting level.
    @Override
    @Transactional(readOnly = true)
    public GreenBeanForwardTrace traceForward(Collection<UUID> processingBatchIds, Collection<UUID> purchaseIds) {
        if (processingBatchIds.isEmpty() && purchaseIds.isEmpty()) {
            return GreenBeanForwardTrace.empty();
        }
        List<GreenBeanLot> roots = greenBeanLotRepository.findEnteringStockFrom(nonEmpty(processingBatchIds), nonEmpty(purchaseIds));
        List<GreenBeanSorting> sortings = roots.isEmpty() ? List.of()
                : greenBeanSortingRepository.findBySourceLotIdInOrderBySortedDateAscCreatedAtAscIdAsc(
                        roots.stream().map(GreenBeanLot::getId).toList());
        List<GreenBeanLot> outputs = sortings.isEmpty() ? List.of()
                : greenBeanLotRepository.findBySourceSortingIdInOrderByCreatedAtAscIdAsc(
                        sortings.stream().map(GreenBeanSorting::getId).toList());
        Map<UUID, List<GreenBeanLot>> outputsBySorting = outputs.stream()
                .collect(Collectors.groupingBy(lot -> lot.getSourceSorting().getId()));

        List<GreenBeanLot> lots = new ArrayList<>(roots);
        lots.addAll(outputs);
        List<GreenBeanDispositionResponse> dispositions = lots.isEmpty() ? List.of()
                : greenBeanDispositionRepository.findByLotIdInOrderByDispositionDateAscCreatedAtAscIdAsc(
                        lots.stream().map(GreenBeanLot::getId).toList())
                .stream().map(GreenBeanDispositionResponse::from).toList();
        return new GreenBeanForwardTrace(
                lots.stream().map(GreenBeanLotResponse::from).toList(),
                sortings.stream().map(sorting -> {
                    List<GreenBeanLot> sortingOutputs = outputsBySorting.getOrDefault(sorting.getId(), List.of());
                    return GreenBeanSortingResponse.from(sorting, outputLotId(sortingOutputs, GreenBeanGrade.GOOD),
                            outputLotId(sortingOutputs, GreenBeanGrade.DEFECT));
                }).toList(),
                dispositions);
    }

    // Never binds an empty list to IN; a nil UUID matches no row.
    private static Collection<UUID> nonEmpty(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of(new UUID(0, 0)) : ids;
    }

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final GreenBeanLotRepository greenBeanLotRepository;
    private final PurchaseService purchaseService;
    private final InventoryService inventoryService;
    private final GreenBeanSortingRepository greenBeanSortingRepository;
    private final GreenBeanDispositionRepository greenBeanDispositionRepository;
    private final GreenBeanWeighingRepository greenBeanWeighingRepository;

    public GreenBeanLotServiceImpl(
            GreenBeanLotRepository greenBeanLotRepository,
            PurchaseService purchaseService,
            InventoryService inventoryService,
            GreenBeanSortingRepository greenBeanSortingRepository,
            GreenBeanDispositionRepository greenBeanDispositionRepository,
            GreenBeanWeighingRepository greenBeanWeighingRepository
    ) {
        this.greenBeanWeighingRepository = greenBeanWeighingRepository;
        this.greenBeanSortingRepository = greenBeanSortingRepository;
        this.greenBeanDispositionRepository = greenBeanDispositionRepository;
        this.greenBeanLotRepository = greenBeanLotRepository;
        this.purchaseService = purchaseService;
        this.inventoryService = inventoryService;
    }

    @Override
    @Transactional(readOnly = true)
    public GreenBeanTraceResponse trace(UUID id) {
        GreenBeanLot lot = greenBeanLotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Green bean lot not found: " + id));

        return GreenBeanTraceResponse.of(lot);
    }

    @Override
    public GreenBeanLotResponse createFromPurchase(CreateGreenBeanLotRequest request) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(request.lotCode())) {
            throw new DuplicateResourceException(
                    "Green bean lot already exists: " + request.lotCode()
            );
        }

        Purchase purchase = purchaseService.lockGreenBeanPurchaseForAllocation(request.purchaseId());
        purchase.ensureCanAllocate(
                greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId()),
                request.initialWeightKg()
        );

        GreenBeanLot saved = greenBeanLotRepository.save(new GreenBeanLot(
                purchase,
                request.lotCode(),
                request.initialWeightKg(),
                request.processingMethod(),
                request.hullingDate()
        ));

        inventoryService.record(
                saved.getId(),
                InventoryLotType.GREEN_BEAN,
                InventoryTransactionType.IN,
                saved.getInitialWeightKg(),
                "PURCHASE",
                purchase.getId()
        );

        return GreenBeanLotResponse.from(saved);
    }

    // Not a default method on the interface: the class-level @Transactional of this proxy would not cover it.
    @Override
    @Transactional(readOnly = true)
    public PageResponse<GreenBeanLotResponse> findAll(PageQuery query) {
        return findAll(query, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GreenBeanLotResponse> findAll(PageQuery query, GreenBeanGrade grade, GreenBeanLotStatus status) {
        return PageResponse.of(greenBeanLotRepository.findAllFiltered(grade, status, query.toPageable(LIST_ORDER)),
                GreenBeanLotResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public GreenBeanLotResponse findById(UUID id) {
        GreenBeanLot lot = greenBeanLotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Green bean lot not found: " + id
                ));

        return GreenBeanLotResponse.from(lot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public GreenBeanLot createFromProcessingBatch(
            ProcessingBatch completedBatch,
            String lotCode,
            LocalDate hullingDate
    ) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(lotCode)) {
            throw new DuplicateResourceException(
                    "Green bean lot already exists: " + lotCode
            );
        }

        return greenBeanLotRepository.save(
                new GreenBeanLot(completedBatch, lotCode, hullingDate)
        );
    }

    @Override
    public GreenBeanSortingResponse sort(UUID lotId, SortGreenBeanLotRequest request) {

        String goodLotCode = requireCodeWhenWeighed("GOOD", request.goodWeightKg(), request.goodLotCode());
        String defectLotCode = requireCodeWhenWeighed("DEFECT", request.defectWeightKg(), request.defectLotCode());
        if (goodLotCode != null && goodLotCode.equalsIgnoreCase(defectLotCode)) {
            throw new BusinessRuleViolationException("GOOD and DEFECT lots need different lot codes");
        }

        GreenBeanLot source = lockLot(lotId);
        GreenBeanSorting sorting = greenBeanSortingRepository.save(source.sort(
                request.sortedDate(),
                request.inputWeightKg(),
                request.goodWeightKg(),
                request.defectWeightKg(),
                request.notes()
        ));

        inventoryService.record(source.getId(), InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_SORTING,
                sorting.getInputWeightKg(), "GREEN_BEAN_SORTING", sorting.getId());

        UUID goodLotId = createSortedLot(sorting, goodLotCode, sorting.getGoodWeightKg(), GreenBeanGrade.GOOD);
        UUID defectLotId = createSortedLot(sorting, defectLotCode, sorting.getDefectWeightKg(), GreenBeanGrade.DEFECT);

        return GreenBeanSortingResponse.from(sorting, goodLotId, defectLotId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GreenBeanSortingResponse> findSortings(UUID lotId) {

        if (!greenBeanLotRepository.existsById(lotId)) {
            throw new ResourceNotFoundException("Green bean lot not found: " + lotId);
        }

        return greenBeanSortingRepository.findBySourceLotIdOrderBySortedDateAscCreatedAtAsc(lotId)
                .stream()
                .map(sorting -> {
                    List<GreenBeanLot> outputs = greenBeanLotRepository.findBySourceSortingId(sorting.getId());
                    return GreenBeanSortingResponse.from(sorting, outputLotId(outputs, GreenBeanGrade.GOOD),
                            outputLotId(outputs, GreenBeanGrade.DEFECT));
                })
                .toList();
    }

    @Override
    public GreenBeanDispositionResponse dispose(UUID lotId, DisposeGreenBeanRequest request) {

        GreenBeanLot lot = lockLot(lotId);
        GreenBeanDisposition disposition = greenBeanDispositionRepository.save(lot.dispose(
                request.dispositionType(),
                request.dispositionDate(),
                request.weightKg(),
                request.notes()
        ));

        inventoryService.record(lot.getId(), InventoryLotType.GREEN_BEAN, InventoryTransactionType.OUT_DISPOSAL,
                disposition.getWeightKg(), "GREEN_BEAN_DISPOSITION", disposition.getId());

        return GreenBeanDispositionResponse.from(disposition);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public GreenBeanLot consumeForRoasting(UUID lotId, BigDecimal quantityKg, LocalDate roastDate) {

        GreenBeanLot lot = lockLot(lotId);
        lot.consumeForRoasting(quantityKg, roastDate);
        return greenBeanLotRepository.save(lot);
    }

    @Override
    public WeighingResponse recordWeighing(UUID lotId, RecordWeighingRequest request) {

        GreenBeanLot lot = lockLot(lotId);
        GreenBeanWeighing weighing = greenBeanWeighingRepository.save(
                lot.recordWeighing(request.weighedDate(), request.measuredWeightKg(), request.reason(), request.notes()));

        StockAdjustment.typeFor(weighing.getRecordedWeightKg(), weighing.getMeasuredWeightKg())
                .ifPresent(type -> inventoryService.record(lot.getId(), InventoryLotType.GREEN_BEAN, type,
                        weighing.getDifferenceKg().abs(), "GREEN_BEAN_WEIGHING", weighing.getId()));

        return weighing.toResponse();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WeighingResponse> findWeighings(UUID lotId) {

        if (!greenBeanLotRepository.existsById(lotId)) {
            throw new ResourceNotFoundException("Green bean lot not found: " + lotId);
        }

        return greenBeanWeighingRepository.findByLotIdOrderByWeighedDateAscCreatedAtAsc(lotId)
                .stream()
                .map(GreenBeanWeighing::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GreenBeanDispositionResponse> findDispositions(UUID lotId) {
        if (!greenBeanLotRepository.existsById(lotId)) {
            throw new ResourceNotFoundException("Green bean lot not found: " + lotId);
        }
        return greenBeanDispositionRepository.findByLotIdOrderByDispositionDateAscCreatedAtAscIdAsc(lotId).stream()
                .map(GreenBeanDispositionResponse::from)
                .toList();
    }

    private GreenBeanLot lockLot(UUID lotId) {
        return greenBeanLotRepository.findByIdForUpdate(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Green bean lot not found: " + lotId));
    }

    private String requireCodeWhenWeighed(String grade, BigDecimal weightKg, String lotCode) {
        if (weightKg.signum() <= 0) {
            return null;
        }
        if (lotCode == null || lotCode.isBlank()) {
            throw new BusinessRuleViolationException(grade + " lot code is required when " + grade + " weight is above zero");
        }
        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(lotCode)) {
            throw new DuplicateResourceException("Green bean lot already exists: " + lotCode);
        }
        return lotCode;
    }

    private UUID createSortedLot(GreenBeanSorting sorting, String lotCode, BigDecimal weightKg, GreenBeanGrade grade) {
        if (lotCode == null) {
            return null;
        }

        GreenBeanLot lot = greenBeanLotRepository.save(new GreenBeanLot(sorting, lotCode, weightKg, grade));
        inventoryService.record(lot.getId(), InventoryLotType.GREEN_BEAN, InventoryTransactionType.IN,
                weightKg, "GREEN_BEAN_SORTING", sorting.getId());
        return lot.getId();
    }

    private static UUID outputLotId(List<GreenBeanLot> outputs, GreenBeanGrade grade) {
        return outputs.stream().filter(lot -> lot.getGrade() == grade).map(GreenBeanLot::getId).findFirst().orElse(null);
    }
}
