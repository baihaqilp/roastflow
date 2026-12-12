package com.flx.porto.roastflow.costing.service.impl;

import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.CostCalculator;
import com.flx.porto.roastflow.costing.model.CostEntry;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.CreateCostEntryRequest;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;
import com.flx.porto.roastflow.costing.repository.CostEntryRepository;
import com.flx.porto.roastflow.costing.service.CostingService;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;
import com.flx.porto.roastflow.sales.service.PackagingService;
import com.flx.porto.roastflow.sales.service.SaleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class CostingServiceImpl implements CostingService {

    private static final BigDecimal HUNDRED = new BigDecimal(100);

    private final CostEntryRepository costEntryRepository;
    private final PurchaseService purchaseService;
    private final CherryLotService cherryLotService;
    private final ProcessingBatchService processingBatchService;
    private final GreenBeanLotService greenBeanLotService;
    private final RoastingBatchService roastingBatchService;
    private final PackagingService packagingService;
    private final SaleService saleService;

    public CostingServiceImpl(
            CostEntryRepository costEntryRepository,
            PurchaseService purchaseService,
            CherryLotService cherryLotService,
            ProcessingBatchService processingBatchService,
            GreenBeanLotService greenBeanLotService,
            RoastingBatchService roastingBatchService,
            PackagingService packagingService,
            SaleService saleService
    ) {
        this.costEntryRepository = costEntryRepository;
        this.purchaseService = purchaseService;
        this.cherryLotService = cherryLotService;
        this.processingBatchService = processingBatchService;
        this.greenBeanLotService = greenBeanLotService;
        this.roastingBatchService = roastingBatchService;
        this.packagingService = packagingService;
        this.saleService = saleService;
    }

    // The batch is looked up through its owning module, which answers 404 for an unknown id.
    @Override
    public CostEntryResponse addEntry(CreateCostEntryRequest request) {
        if (request.targetType() == CostTargetType.PROCESSING_BATCH) {
            processingBatchService.findById(request.targetId());
        } else {
            roastingBatchService.findById(request.targetId());
        }
        return CostEntryResponse.from(costEntryRepository.save(new CostEntry(request.targetType(), request.targetId(),
                request.category(), request.amount(), request.notes())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CostEntryResponse> findEntries(CostTargetType targetType, UUID targetId) {
        return costEntryRepository.findByTargetTypeAndTargetIdOrderByCreatedAtAscIdAsc(targetType, targetId).stream()
                .map(CostEntryResponse::from)
                .toList();
    }

    // A cost is not a stock movement, so a mistaken one is removed rather than reversed (ADR-033).
    @Override
    public void deleteEntry(UUID id) {
        if (!costEntryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Cost entry not found: " + id);
        }
        costEntryRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public SaleCostingResponse costSale(UUID saleId) {
        List<SoldLineCostInput> lines = saleService.findSoldLines(saleId);
        List<CostCalculator.LineCost> costs = calculator().costLines(lines);
        List<SaleCostingResponse.LineCosting> lineCostings = costs.stream()
                .map(cost -> new SaleCostingResponse.LineCosting(cost.line().lineNo(), cost.line().description(),
                        cost.line().quantity(), cost.revenue(), cost.cost(), cost.profit()))
                .toList();
        BigDecimal revenue = sum(costs.stream().map(CostCalculator.LineCost::revenue).toList());
        BigDecimal cost = sum(costs.stream().map(CostCalculator.LineCost::cost).toList());
        SoldLineCostInput first = lines.getFirst();
        return new SaleCostingResponse(saleId, first.saleCode(), first.saleStatus(), lineCostings, revenue, cost,
                revenue.subtract(cost), marginPercent(revenue, cost));
    }

    // One query per module for the whole graph; fine for one business, revisit with a snapshot if reports get slow.
    private CostCalculator calculator() {
        Map<UUID, BigDecimal> processingExtras = new HashMap<>();
        Map<UUID, BigDecimal> roastingExtras = new HashMap<>();
        costEntryRepository.sumByTarget().forEach(total ->
                (total.getTargetType() == CostTargetType.PROCESSING_BATCH ? processingExtras : roastingExtras)
                        .put(total.getTargetId(), total.getTotal()));
        return new CostCalculator(new CostCalculator.Inputs(
                purchaseService.findCostInputs(),
                cherryLotService.findCostInputs(),
                processingBatchService.findCostInputs(),
                greenBeanLotService.findCostInputs(),
                roastingBatchService.findCostInputs(),
                packagingService.findCostInputs(),
                processingExtras,
                roastingExtras));
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static BigDecimal marginPercent(BigDecimal revenue, BigDecimal cost) {
        if (revenue.signum() == 0) {
            return null;
        }
        return revenue.subtract(cost).multiply(HUNDRED).divide(revenue, 2, RoundingMode.HALF_UP);
    }
}
