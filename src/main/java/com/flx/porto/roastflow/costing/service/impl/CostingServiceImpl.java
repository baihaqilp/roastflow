package com.flx.porto.roastflow.costing.service.impl;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.CostCalculator;
import com.flx.porto.roastflow.costing.model.CostEntry;
import com.flx.porto.roastflow.costing.model.dto.CostEntryResponse;
import com.flx.porto.roastflow.costing.model.dto.CreateCostEntryRequest;
import com.flx.porto.roastflow.costing.model.dto.ProductProfitReport;
import com.flx.porto.roastflow.costing.model.dto.PurchaseCostingResponse;
import com.flx.porto.roastflow.costing.model.dto.PurchaseProfit;
import com.flx.porto.roastflow.costing.model.dto.SaleCostingResponse;
import com.flx.porto.roastflow.costing.repository.CostEntryRepository;
import com.flx.porto.roastflow.costing.service.CostingService;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class CostingServiceImpl implements CostingService {

    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final long MAX_REPORT_DAYS = 366;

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
        List<CostCalculator.LineCost> costs = new CostCalculator(costingInputs()).costLines(lines);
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

    @Override
    @Transactional(readOnly = true)
    public ProductProfitReport productReport(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BusinessRuleViolationException("The end date cannot be before the start date");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_REPORT_DAYS) {
            throw new BusinessRuleViolationException("A report covers at most " + MAX_REPORT_DAYS + " days");
        }
        List<CostCalculator.LineCost> costs = new CostCalculator(costingInputs()).costLines(saleService.findKeptSoldLines(from, to));
        Map<String, List<CostCalculator.LineCost>> byProduct = new LinkedHashMap<>();
        costs.forEach(cost -> byProduct.computeIfAbsent(cost.line().lineType() + ":" + cost.line().sourceId(),
                key -> new ArrayList<>()).add(cost));
        List<ProductProfitReport.ProductProfit> rows = byProduct.values().stream().map(group -> {
            // Lines come oldest first, so the last one carries the product's current name.
            SoldLineCostInput latest = group.getLast().line();
            BigDecimal revenue = sum(group.stream().map(CostCalculator.LineCost::revenue).toList());
            BigDecimal cost = sum(group.stream().map(CostCalculator.LineCost::cost).toList());
            return new ProductProfitReport.ProductProfit(latest.lineType(), latest.sourceId(), latest.description(),
                    sum(group.stream().map(line -> line.line().quantity()).toList()), revenue, cost, revenue.subtract(cost),
                    marginPercent(revenue, cost));
        }).sorted(Comparator.comparing(ProductProfitReport.ProductProfit::profit).reversed()
                .thenComparing(ProductProfitReport.ProductProfit::description)).toList();
        BigDecimal revenue = sum(rows.stream().map(ProductProfitReport.ProductProfit::revenue).toList());
        BigDecimal cost = sum(rows.stream().map(ProductProfitReport.ProductProfit::cost).toList());
        return new ProductProfitReport(from, to, rows, revenue, cost, revenue.subtract(cost), marginPercent(revenue, cost));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseProfit> purchaseReport() {
        CostCalculator.Inputs inputs = costingInputs();
        Map<UUID, List<CostCalculator.PurchaseShare>> shares = sharesByPurchase(new CostCalculator(inputs));
        return inputs.purchases().stream()
                .sorted(Comparator.comparing(PurchaseCostInput::purchaseDate).reversed().thenComparing(PurchaseCostInput::purchaseId))
                .map(purchase -> purchaseProfit(purchase, shares.getOrDefault(purchase.purchaseId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseCostingResponse purchaseDetail(UUID purchaseId) {
        CostCalculator.Inputs inputs = costingInputs();
        PurchaseCostInput purchase = inputs.purchases().stream()
                .filter(candidate -> candidate.purchaseId().equals(purchaseId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Purchase not found: " + purchaseId));
        CostCalculator calculator = new CostCalculator(inputs);
        return new PurchaseCostingResponse(
                purchaseProfit(purchase, sharesByPurchase(calculator).getOrDefault(purchaseId, List.of())),
                calculator.trace(purchaseId));
    }

    private Map<UUID, List<CostCalculator.PurchaseShare>> sharesByPurchase(CostCalculator calculator) {
        return calculator.costLines(saleService.findAllKeptSoldLines()).stream()
                .flatMap(cost -> calculator.shareByPurchase(cost).stream())
                .collect(Collectors.groupingBy(CostCalculator.PurchaseShare::purchaseId));
    }

    private static PurchaseProfit purchaseProfit(PurchaseCostInput purchase, List<CostCalculator.PurchaseShare> shares) {
        BigDecimal revenue = sum(shares.stream().map(CostCalculator.PurchaseShare::revenue).toList());
        BigDecimal cost = sum(shares.stream().map(CostCalculator.PurchaseShare::cost).toList());
        return new PurchaseProfit(purchase.purchaseId(), purchase.purchaseDate(), purchase.supplierName(), purchase.commodity(),
                purchase.totalWeightKg(),
                purchase.pricePerKg().multiply(purchase.totalWeightKg()).setScale(2, RoundingMode.HALF_UP),
                revenue, cost, revenue.subtract(cost), marginPercent(revenue, cost));
    }

    // One query per module for the whole graph; fine for one business, revisit with a snapshot if reports get slow.
    private CostCalculator.Inputs costingInputs() {
        Map<UUID, BigDecimal> processingExtras = new HashMap<>();
        Map<UUID, BigDecimal> roastingExtras = new HashMap<>();
        costEntryRepository.sumByTarget().forEach(total ->
                (total.getTargetType() == CostTargetType.PROCESSING_BATCH ? processingExtras : roastingExtras)
                        .put(total.getTargetId(), total.getTotal()));
        return new CostCalculator.Inputs(
                purchaseService.findCostInputs(),
                cherryLotService.findCostInputs(),
                processingBatchService.findCostInputs(),
                greenBeanLotService.findCostInputs(),
                roastingBatchService.findCostInputs(),
                packagingService.findCostInputs(),
                processingExtras,
                roastingExtras);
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
