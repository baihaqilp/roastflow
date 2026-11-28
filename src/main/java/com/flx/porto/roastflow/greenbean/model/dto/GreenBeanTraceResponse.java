package com.flx.porto.roastflow.greenbean.model.dto;

import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStepType;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.Purchase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Backward trace: lineage runs from the requested lot up to the lot that entered stock, then its origin.
public record GreenBeanTraceResponse(List<TracedLot> lineage, TracedOrigin origin) {

    public record TracedLot(UUID lotId, String lotCode, GreenBeanGrade grade, ProcessingMethod processingMethod,
                            BigDecimal initialWeightKg, LocalDate hullingDate, UUID sourceSortingId, LocalDate sortedDate) {
    }

    public record TracedOrigin(String sourceType, TracedProcessingBatch processingBatch, TracedCherryLot cherryLot,
                               TracedPurchase purchase) {
    }

    public record TracedProcessingBatch(UUID id, String batchCode, ProcessingMethod processingMethod, LocalDate startDate,
                                        List<TracedStep> steps, LocalDate dryingStartDate, LocalDate dryingEndDate,
                                        BigDecimal inputWeightKg, BigDecimal outputGreenBeanKg) {
    }

    public record TracedStep(ProcessingStepType stepType, LocalDate startDate, LocalDate endDate, BigDecimal weightKg) {
    }

    public record TracedCherryLot(UUID id, String lotCode, BigDecimal initialWeightKg) {
    }

    public record TracedPurchase(UUID id, PurchaseCommodity commodity, LocalDate purchaseDate, String supplierName,
                                 String farmName, String farmOrigin, String varietyName, BigDecimal totalWeightKg) {
    }

    public static GreenBeanTraceResponse of(GreenBeanLot lot) {
        List<TracedLot> lineage = new ArrayList<>();
        GreenBeanLot current = lot;
        while (true) {
            lineage.add(new TracedLot(current.getId(), current.getLotCode(), current.getGrade(),
                    current.getProcessingMethod(), current.getInitialWeightKg(), current.getHullingDate(),
                    current.getSourceSorting() == null ? null : current.getSourceSorting().getId(),
                    current.getSourceSorting() == null ? null : current.getSourceSorting().getSortedDate()));
            if (current.getSourceSorting() == null) {
                break;
            }
            current = current.getSourceSorting().getSourceLot();
        }
        return new GreenBeanTraceResponse(List.copyOf(lineage), originOf(current));
    }

    private static TracedOrigin originOf(GreenBeanLot root) {
        ProcessingBatch batch = root.getProcessingBatch();
        if (batch == null) {
            return new TracedOrigin("PURCHASE", null, null, purchaseOf(root.getPurchase()));
        }

        CherryLot cherryLot = batch.getCherryLot();
        List<TracedStep> steps = batch.getSteps().stream()
                .map(step -> new TracedStep(step.getStepType(), step.getStartDate(), step.getEndDate(), step.getWeightKg()))
                .toList();
        return new TracedOrigin(
                "PROCESSING_BATCH",
                new TracedProcessingBatch(batch.getId(), batch.getBatchCode(), batch.getProcessingMethod(), batch.getStartDate(),
                        steps, batch.getDryingStartDate(), batch.getDryingEndDate(), batch.getInputWeightKg(),
                        batch.getOutputGreenBeanKg()),
                new TracedCherryLot(cherryLot.getId(), cherryLot.getLotCode(), cherryLot.getInitialWeightKg()),
                purchaseOf(cherryLot.getPurchase())
        );
    }

    private static TracedPurchase purchaseOf(Purchase purchase) {
        return new TracedPurchase(purchase.getId(), purchase.getCommodity(), purchase.getPurchaseDate(),
                purchase.getSupplier().getName(), purchase.getFarm().getName(), purchase.getFarm().getOrigin(),
                purchase.getVariety().getName(), purchase.getTotalWeightKg());
    }
}
