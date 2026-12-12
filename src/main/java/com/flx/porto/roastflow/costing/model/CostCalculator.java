package com.flx.porto.roastflow.costing.model;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanCostInputs;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotCostInput;
import com.flx.porto.roastflow.greenbean.model.dto.SortingCostInput;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchCostInput;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotCostInput;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
import com.flx.porto.roastflow.roasting.model.dto.RoastedLotCostInput;
import com.flx.porto.roastflow.sales.model.dto.PackagingCostInput;
import com.flx.porto.roastflow.sales.model.dto.SoldLineCostInput;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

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
            cost = cost.add(switch (allocation.lotType()) {
                case PACKAGED_COFFEE -> packagingCostPerPcs(allocation.lotId()).multiply(BigDecimal.valueOf(allocation.pcs()));
                case ROASTED_COFFEE -> allocation.quantityKg().multiply(roastedCostPerKg(allocation.lotId()));
                case GREEN_BEAN -> allocation.quantityKg().multiply(greenBeanCostPerKg(allocation.lotId()));
                case CHERRY -> throw new IllegalStateException("Cherry is never sold: line " + line.lineNo() + " of " + line.saleCode());
            });
        }
        return cost.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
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
