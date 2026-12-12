package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.greenbean.model.dto.SortingCostInput;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotCostInput;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanCostInputs;
import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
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

    private final CodeFormatService codeFormatService;

    public GreenBeanLotServiceImpl(
            GreenBeanLotRepository greenBeanLotRepository,
            PurchaseService purchaseService,
            InventoryService inventoryService,
            GreenBeanSortingRepository greenBeanSortingRepository,
            GreenBeanDispositionRepository greenBeanDispositionRepository,
            GreenBeanWeighingRepository greenBeanWeighingRepository,
            CodeFormatService codeFormatService
    ) {
        this.codeFormatService = codeFormatService;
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

        String manualCode = manualCode(request.lotCode());

        Purchase purchase = purchaseService.lockGreenBeanPurchaseForAllocation(request.purchaseId());
        purchase.ensureCanAllocate(
                greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId()),
                request.initialWeightKg()
        );

        String lotCode = manualCode.isEmpty()
                ? generateLotCode(purchase.getPurchaseDate(), request.processingMethod())
                : manualCode;

        GreenBeanLot saved = greenBeanLotRepository.save(new GreenBeanLot(
                purchase,
                lotCode,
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

        String manualCode = manualCode(lotCode);
        String code = manualCode.isEmpty()
                ? generateLotCode(hullingDate, completedBatch.getProcessingMethod())
                : manualCode;

        return greenBeanLotRepository.save(
                new GreenBeanLot(completedBatch, code, hullingDate)
        );
    }

    @Override
    public GreenBeanSortingResponse sort(UUID lotId, SortGreenBeanLotRequest request) {

        // A code typed for a zero-weight output is ignored, as no lot is created for it.
        String goodManual = request.goodWeightKg().signum() > 0 ? manualCode(request.goodLotCode()) : "";
        String defectManual = request.defectWeightKg().signum() > 0 ? manualCode(request.defectLotCode()) : "";
        if (!goodManual.isEmpty() && goodManual.equalsIgnoreCase(defectManual)) {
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

        String goodLotCode = sortedLotCode(CodeType.SORTED_GOOD, sorting, source, goodManual, defectManual);
        UUID goodLotId = createSortedLot(sorting, goodLotCode, sorting.getGoodWeightKg(), GreenBeanGrade.GOOD);
        String defectLotCode = sortedLotCode(CodeType.SORTED_DEFECT, sorting, source, defectManual, goodLotCode);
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

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public GreenBeanLotResponse consumeForSale(UUID lotId, BigDecimal quantityKg, LocalDate saleDate) {
        GreenBeanLot lot = lockLot(lotId);
        lot.consumeForSale(quantityKg, saleDate);
        return GreenBeanLotResponse.from(lot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void returnFromSale(UUID lotId, BigDecimal quantityKg) {
        lockLot(lotId).returnFromSale(quantityKg);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GreenBeanLotResponse> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return greenBeanLotRepository.findAllById(ids).stream().map(GreenBeanLotResponse::from).toList();
    }

    private GreenBeanLot lockLot(UUID lotId) {
        return greenBeanLotRepository.findByIdForUpdate(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Green bean lot not found: " + lotId));
    }

    // Trimmed hand-typed code, or "" when the code should be generated; a taken code is refused before any stock moves.
    private String manualCode(String lotCode) {
        String code = lotCode == null ? "" : lotCode.trim();
        if (!code.isEmpty() && greenBeanLotRepository.existsByLotCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("Green bean lot already exists: " + code);
        }
        return code;
    }

    private String generateLotCode(LocalDate eventDate, ProcessingMethod method) {
        return codeFormatService.generate(CodeType.GREEN_BEAN_LOT, eventDate, Map.of("METHOD", method.codeAbbreviation()),
                greenBeanLotRepository::existsByLotCodeIgnoreCase);
    }

    // A zero-weight output creates no lot, so it gets no code and uses up no number.
    private String sortedLotCode(CodeType type, GreenBeanSorting sorting, GreenBeanLot source, String manual, String siblingCode) {
        BigDecimal weightKg = type == CodeType.SORTED_GOOD ? sorting.getGoodWeightKg() : sorting.getDefectWeightKg();
        if (weightKg.signum() <= 0) {
            return null;
        }
        if (!manual.isEmpty()) {
            return manual;
        }
        return codeFormatService.generate(type, sorting.getSortedDate(), Map.of("PARENT", source.getLotCode()),
                code -> code.equalsIgnoreCase(siblingCode) || greenBeanLotRepository.existsByLotCodeIgnoreCase(code));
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

    @Override
    @Transactional(readOnly = true)
    public GreenBeanCostInputs findCostInputs() {
        return new GreenBeanCostInputs(
                greenBeanLotRepository.findAll().stream().map(GreenBeanLotCostInput::from).toList(),
                greenBeanSortingRepository.findAll().stream().map(SortingCostInput::from).toList());
    }
}
