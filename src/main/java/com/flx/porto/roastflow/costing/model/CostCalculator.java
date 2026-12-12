package com.flx.porto.roastflow.costing.model;

import com.flx.porto.roastflow.costing.common.CostStage;
import com.flx.porto.roastflow.costing.model.dto.PurchaseCostingResponse;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanCostInputs;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotCostInput;
import com.flx.porto.roastflow.greenbean.model.dto.SortingCostInput;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchCostInput;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotCostInput;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
import com.flx.porto.roastflow.roasting.model.dto.RoastedLotCostInput;
import com.flx.porto.roastflow.sales.model.dto.PackagingCostInput;
import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Cost of goods following the traceability graph (ADR-033): each lot's cost per kg is what went into it divided by the
 * weight that actually came out, so every loss on the way raises the cost of what is left.
 */
public final class CostCalculator {

    // Intermediate cost per kg keeps 6 decimals so rounding happens once, on money shown to people (ADR-013).
    static final int PER_KG_SCALE = 6;
    private static final int MONEY_SCALE = 2;

    public record Inputs(List<PurchaseCostInput> purchases, List<CherryLotCostInput> cherryLots,
                         List<ProcessingBatchCostInput> processingBatches, GreenBeanCostInputs greenBean,
                         List<RoastedLotCostInput> roastedLots, List<PackagingCostInput> packagingRuns,
                         Map<UUID, BigDecimal> extraCostByProcessingBatch, Map<UUID, BigDecimal> extraCostByRoastingBatch) {
    }

    // revenue is the line amount after its share of the receipt discount; shipping is passed on to the courier, not earned.
    public record LineCost(SoldLineCostInput line, BigDecimal revenue, BigDecimal cost) {

        public BigDecimal profit() {
            return revenue.subtract(cost);
        }
    }

    public record PurchaseShare(UUID purchaseId, BigDecimal revenue, BigDecimal cost) {
    }

    private final Map<UUID, PurchaseCostInput> purchases;
    private final Map<UUID, CherryLotCostInput> cherryLots;
    private final Map<UUID, ProcessingBatchCostInput> processingBatches;
    private final Map<UUID, GreenBeanLotCostInput> greenBeanLots;
    private final Map<UUID, SortingCostInput> sortings;
    private final Map<UUID, RoastedLotCostInput> roastedLots;
    private final Map<UUID, PackagingCostInput> packagingRuns;
    private final Inputs inputs;
    private final Map<UUID, BigDecimal> greenBeanCostPerKg = new HashMap<>();

    public CostCalculator(Inputs inputs) {
        this.inputs = inputs;
        this.purchases = index(inputs.purchases(), PurchaseCostInput::purchaseId);
        this.cherryLots = index(inputs.cherryLots(), CherryLotCostInput::cherryLotId);
        this.processingBatches = index(inputs.processingBatches(), ProcessingBatchCostInput::batchId);
        this.greenBeanLots = index(inputs.greenBean().lots(), GreenBeanLotCostInput::lotId);
        this.sortings = index(inputs.greenBean().sortings(), SortingCostInput::sortingId);
        this.roastedLots = index(inputs.roastedLots(), RoastedLotCostInput::roastedLotId);
        this.packagingRuns = index(inputs.packagingRuns(), PackagingCostInput::runId);
    }

    private static <T> Map<UUID, T> index(List<T> items, Function<T, UUID> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    public BigDecimal cherryCostPerKg(UUID cherryLotId) {
        return purchase(required(cherryLots, cherryLotId, "cherry lot").purchaseId()).pricePerKg();
    }

    // Cherry going in plus the batch's own costs, spread over the green bean that came out.
    public BigDecimal processingBatchCost(UUID batchId) {
        ProcessingBatchCostInput batch = required(processingBatches, batchId, "processing batch");
        return batch.inputWeightKg().multiply(cherryCostPerKg(batch.cherryLotId()))
                .add(inputs.extraCostByProcessingBatch().getOrDefault(batchId, BigDecimal.ZERO));
    }

    public BigDecimal greenBeanCostPerKg(UUID lotId) {
        BigDecimal known = greenBeanCostPerKg.get(lotId);
        if (known != null) {
            return known;
        }
        GreenBeanLotCostInput lot = required(greenBeanLots, lotId, "green bean lot");
        BigDecimal cost;
        if (lot.purchaseId() != null) {
            cost = purchase(lot.purchaseId()).pricePerKg();
        } else if (lot.processingBatchId() != null) {
            cost = perKg(processingBatchCost(lot.processingBatchId()), lot.initialWeightKg());
        } else if (lot.grade() == GreenBeanGrade.GOOD) {
            // GOOD carries the whole cost of what was sorted; DEFECT is treated as waste with no cost (owner's choice).
            SortingCostInput sorting = required(sortings, lot.sourceSortingId(), "sorting");
            cost = perKg(sorting.inputWeightKg().multiply(greenBeanCostPerKg(sorting.sourceLotId())), sorting.goodWeightKg());
        } else {
            cost = BigDecimal.ZERO.setScale(PER_KG_SCALE);
        }
        greenBeanCostPerKg.put(lotId, cost);
        return cost;
    }

    public BigDecimal roastedCostPerKg(UUID roastedLotId) {
        RoastedLotCostInput lot = required(roastedLots, roastedLotId, "roasted coffee lot");
        BigDecimal in = lot.inputWeightKg().multiply(greenBeanCostPerKg(lot.greenBeanLotId()))
                .add(inputs.extraCostByRoastingBatch().getOrDefault(lot.roastingBatchId(), BigDecimal.ZERO));
        return perKg(in, lot.outputWeightKg());
    }

    // The coffee actually taken from the roast, including grinding loss, plus the pouch and label of each piece.
    public BigDecimal packagingCostPerPcs(UUID runId) {
        PackagingCostInput run = required(packagingRuns, runId, "packaging run");
        BigDecimal coffee = run.roastedUsedKg().multiply(roastedCostPerKg(run.roastedLotId()))
                .divide(BigDecimal.valueOf(run.pcs()), PER_KG_SCALE, RoundingMode.HALF_UP);
        return coffee.add(run.packagingCostPerPcs());
    }

    public List<LineCost> costLines(List<SoldLineCostInput> lines) {
        Map<UUID, List<SoldLineCostInput>> bySale = new LinkedHashMap<>();
        lines.forEach(line -> bySale.computeIfAbsent(line.saleId(), sale -> new ArrayList<>()).add(line));
        List<LineCost> costs = new ArrayList<>();
        bySale.values().forEach(saleLines -> {
            List<BigDecimal> discounts = shareDiscount(saleLines);
            for (int i = 0; i < saleLines.size(); i++) {
                SoldLineCostInput line = saleLines.get(i);
                costs.add(new LineCost(line, line.lineAmount().subtract(discounts.get(i)), lineCost(line)));
            }
        });
        return costs;
    }

    private BigDecimal lineCost(SoldLineCostInput line) {
        BigDecimal cost = BigDecimal.ZERO;
        for (SoldLineCostInput.SoldAllocationCostInput allocation : line.allocations()) {
            cost = cost.add(allocationCost(line, allocation));
        }
        return cost.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal allocationCost(SoldLineCostInput line, SoldLineCostInput.SoldAllocationCostInput allocation) {
        return switch (allocation.lotType()) {
            case PACKAGED_COFFEE -> packagingCostPerPcs(allocation.lotId()).multiply(BigDecimal.valueOf(allocation.pcs()));
            case ROASTED_COFFEE -> allocation.quantityKg().multiply(roastedCostPerKg(allocation.lotId()));
            case GREEN_BEAN -> allocation.quantityKg().multiply(greenBeanCostPerKg(allocation.lotId()));
            case CHERRY -> throw new IllegalStateException("Cherry is never sold: line " + line.lineNo() + " of " + line.saleCode());
        };
    }

    /**
     * Splits a costed line over the purchases its stock came from. Revenue follows the quantity taken from each source and
     * the last share takes the rounding remainder, so purchase totals add up to product totals to the cent.
     */
    public List<PurchaseShare> shareByPurchase(LineCost lineCost) {
        SoldLineCostInput line = lineCost.line();
        List<SoldLineCostInput.SoldAllocationCostInput> allocations = line.allocations();
        if (allocations.isEmpty()) {
            throw new IllegalStateException("Line " + line.lineNo() + " of " + line.saleCode() + " took no stock");
        }
        BigDecimal totalQuantity = allocations.stream().map(CostCalculator::allocatedQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PurchaseShare> shares = new ArrayList<>();
        BigDecimal givenRevenue = BigDecimal.ZERO;
        BigDecimal givenCost = BigDecimal.ZERO;
        for (int i = 0; i < allocations.size(); i++) {
            SoldLineCostInput.SoldAllocationCostInput allocation = allocations.get(i);
            boolean last = i == allocations.size() - 1;
            BigDecimal revenue = last ? lineCost.revenue().subtract(givenRevenue)
                    : lineCost.revenue().multiply(allocatedQuantity(allocation)).divide(totalQuantity, MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal cost = last ? lineCost.cost().subtract(givenCost)
                    : allocationCost(line, allocation).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            shares.add(new PurchaseShare(purchaseOf(allocation), revenue, cost));
            givenRevenue = givenRevenue.add(revenue);
            givenCost = givenCost.add(cost);
        }
        return shares;
    }

    private static BigDecimal allocatedQuantity(SoldLineCostInput.SoldAllocationCostInput allocation) {
        return allocation.lotType() == InventoryLotType.PACKAGED_COFFEE ? BigDecimal.valueOf(allocation.pcs()) : allocation.quantityKg();
    }

    private UUID purchaseOf(SoldLineCostInput.SoldAllocationCostInput allocation) {
        return switch (allocation.lotType()) {
            case PACKAGED_COFFEE -> purchaseOfRoasted(required(packagingRuns, allocation.lotId(), "packaging run").roastedLotId());
            case ROASTED_COFFEE -> purchaseOfRoasted(allocation.lotId());
            case GREEN_BEAN -> purchaseOfGreenBean(allocation.lotId());
            case CHERRY -> throw new IllegalStateException("Cherry is never sold: lot " + allocation.lotId());
        };
    }

    private UUID purchaseOfRoasted(UUID roastedLotId) {
        return purchaseOfGreenBean(required(roastedLots, roastedLotId, "roasted coffee lot").greenBeanLotId());
    }

    private UUID purchaseOfGreenBean(UUID lotId) {
        GreenBeanLotCostInput lot = required(greenBeanLots, lotId, "green bean lot");
        if (lot.purchaseId() != null) {
            return lot.purchaseId();
        }
        if (lot.processingBatchId() != null) {
            UUID cherryLotId = required(processingBatches, lot.processingBatchId(), "processing batch").cherryLotId();
            return required(cherryLots, cherryLotId, "cherry lot").purchaseId();
        }
        return purchaseOfGreenBean(required(sortings, lot.sourceSortingId(), "sorting").sourceLotId());
    }

    // Every lot that came out of one purchase, parents before children, with its cost per kg (per pcs for packaging).
    public List<PurchaseCostingResponse.StageCost> trace(UUID purchaseId) {
        List<PurchaseCostingResponse.StageCost> stages = new ArrayList<>();
        sortedByCode(inputs.cherryLots().stream().filter(lot -> lot.purchaseId().equals(purchaseId)), CherryLotCostInput::lotCode)
                .forEach(cherry -> {
                    stages.add(new PurchaseCostingResponse.StageCost(CostStage.CHERRY_LOT, cherry.cherryLotId(), cherry.lotCode(),
                            null, 0, null, null, money(cherryCostPerKg(cherry.cherryLotId()))));
                    sortedByCode(inputs.processingBatches().stream().filter(batch -> batch.cherryLotId().equals(cherry.cherryLotId())),
                            ProcessingBatchCostInput::batchCode).forEach(batch -> traceBatch(batch, stages));
                });
        sortedByCode(inputs.greenBean().lots().stream().filter(lot -> purchaseId.equals(lot.purchaseId())), GreenBeanLotCostInput::lotCode)
                .forEach(lot -> traceGreenBean(lot, 0, stages));
        return stages;
    }

    private void traceBatch(ProcessingBatchCostInput batch, List<PurchaseCostingResponse.StageCost> stages) {
        BigDecimal output = batch.outputGreenBeanKg();
        // A batch still drying, or canceled, has no green bean yet to spread its cost over.
        BigDecimal perKg = output == null ? null : money(perKg(processingBatchCost(batch.batchId()), output));
        stages.add(new PurchaseCostingResponse.StageCost(CostStage.PROCESSING_BATCH, batch.batchId(), batch.batchCode(),
                batch.status().name(), 1, output, money(inputs.extraCostByProcessingBatch().getOrDefault(batch.batchId(), BigDecimal.ZERO)),
                perKg));
        sortedByCode(inputs.greenBean().lots().stream().filter(lot -> batch.batchId().equals(lot.processingBatchId())),
                GreenBeanLotCostInput::lotCode).forEach(lot -> traceGreenBean(lot, 2, stages));
    }

    private void traceGreenBean(GreenBeanLotCostInput lot, int depth, List<PurchaseCostingResponse.StageCost> stages) {
        stages.add(new PurchaseCostingResponse.StageCost(CostStage.GREEN_BEAN_LOT, lot.lotId(), lot.lotCode(), lot.grade().name(),
                depth, lot.initialWeightKg(), null, money(greenBeanCostPerKg(lot.lotId()))));
        List<UUID> sortingIds = inputs.greenBean().sortings().stream()
                .filter(sorting -> sorting.sourceLotId().equals(lot.lotId())).map(SortingCostInput::sortingId).toList();
        sortedByCode(inputs.greenBean().lots().stream().filter(child -> sortingIds.contains(child.sourceSortingId())),
                GreenBeanLotCostInput::lotCode).forEach(child -> traceGreenBean(child, depth + 1, stages));
        sortedByCode(inputs.roastedLots().stream().filter(roasted -> roasted.greenBeanLotId().equals(lot.lotId())),
                RoastedLotCostInput::batchCode).forEach(roasted -> {
            stages.add(new PurchaseCostingResponse.StageCost(CostStage.ROASTED_LOT, roasted.roastedLotId(), roasted.batchCode(), null,
                    depth + 1, roasted.outputWeightKg(),
                    money(inputs.extraCostByRoastingBatch().getOrDefault(roasted.roastingBatchId(), BigDecimal.ZERO)),
                    money(roastedCostPerKg(roasted.roastedLotId()))));
            sortedByCode(inputs.packagingRuns().stream().filter(run -> run.roastedLotId().equals(roasted.roastedLotId())),
                    PackagingCostInput::code).forEach(run -> stages.add(new PurchaseCostingResponse.StageCost(CostStage.PACKAGING_RUN,
                    run.runId(), run.code(), run.productName(), depth + 2, BigDecimal.valueOf(run.pcs()),
                    money(run.packagingCostPerPcs()), money(packagingCostPerPcs(run.runId())))));
        });
    }

    private static <T> List<T> sortedByCode(Stream<T> items, Function<T, String> code) {
        return items.sorted(Comparator.comparing(code)).toList();
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    // Shared by line amount; the last line takes the rounding remainder so the shares add up to the discount exactly.
    private static List<BigDecimal> shareDiscount(List<SoldLineCostInput> saleLines) {
        BigDecimal discount = saleLines.getFirst().saleDiscount();
        BigDecimal subtotal = saleLines.getFirst().saleSubtotal();
        List<BigDecimal> shares = new ArrayList<>();
        if (discount.signum() == 0 || subtotal.signum() == 0) {
            saleLines.forEach(line -> shares.add(BigDecimal.ZERO));
            return shares;
        }
        BigDecimal given = BigDecimal.ZERO;
        for (int i = 0; i < saleLines.size(); i++) {
            BigDecimal share = i == saleLines.size() - 1
                    ? discount.subtract(given)
                    : discount.multiply(saleLines.get(i).lineAmount()).divide(subtotal, MONEY_SCALE, RoundingMode.HALF_UP);
            shares.add(share);
            given = given.add(share);
        }
        return shares;
    }

    private PurchaseCostInput purchase(UUID purchaseId) {
        return required(purchases, purchaseId, "purchase");
    }

    private static BigDecimal perKg(BigDecimal total, BigDecimal kg) {
        return total.divide(kg, PER_KG_SCALE, RoundingMode.HALF_UP);
    }

    // Every lot points at a source that exists (foreign keys and single-source CHECKs), so a miss is a bug, not bad input.
    private static <T> T required(Map<UUID, T> items, UUID id, String what) {
        T item = items.get(id);
        if (item == null) {
            throw new IllegalStateException("No " + what + " " + id + " in the costing inputs");
        }
        return item;
    }
}
