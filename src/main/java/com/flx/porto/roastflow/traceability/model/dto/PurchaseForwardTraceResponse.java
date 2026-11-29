package com.flx.porto.roastflow.traceability.model.dto;

import com.flx.porto.roastflow.greenbean.common.DispositionType;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.processing.common.ProcessingMethod;
import com.flx.porto.roastflow.processing.common.ProcessingStatus;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.roasting.common.RoastLevel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Forward tree: purchase → cherry lots → batches → green bean lot → sortings → GOOD/DEFECT lots → roasts and dispositions.
public record PurchaseForwardTraceResponse(
        ForwardTracedPurchase purchase,
        List<CherryLotNode> cherryLots,
        List<GreenBeanLotNode> greenBeanLots,
        ForwardTraceSummary summary
) {

    // Named apart from GreenBeanTraceResponse.TracedPurchase: OpenAPI schemas use simple names, so one would overwrite the other.
    public record ForwardTracedPurchase(UUID id, PurchaseCommodity commodity, LocalDate purchaseDate, String supplierName,
                                 String farmName, String varietyName, BigDecimal totalWeightKg) {
    }

    public record CherryLotNode(UUID id, String lotCode, BigDecimal initialWeightKg, BigDecimal remainingWeightKg,
                                List<ProcessingBatchNode> processingBatches) {
    }

    // greenBeanLot is null until the batch is completed.
    public record ProcessingBatchNode(UUID id, String batchCode, ProcessingMethod processingMethod, ProcessingStatus status,
                                      LocalDate startDate, BigDecimal inputWeightKg, BigDecimal outputGreenBeanKg,
                                      GreenBeanLotNode greenBeanLot) {
    }

    public record GreenBeanLotNode(UUID id, String lotCode, GreenBeanGrade grade, BigDecimal initialWeightKg,
                                   BigDecimal remainingWeightKg, List<SortingNode> sortings,
                                   List<DispositionNode> dispositions, List<RoastingBatchNode> roastingBatches) {
    }

    public record SortingNode(UUID id, LocalDate sortedDate, BigDecimal inputWeightKg, BigDecimal goodWeightKg,
                              BigDecimal defectWeightKg, BigDecimal unaccountedWeightKg, GreenBeanLotNode goodLot,
                              GreenBeanLotNode defectLot) {
    }

    public record DispositionNode(UUID id, DispositionType dispositionType, LocalDate dispositionDate, BigDecimal weightKg) {
    }

    public record RoastingBatchNode(UUID id, String batchCode, LocalDate roastDate, RoastLevel roastLevel,
                                    BigDecimal inputWeightKg, BigDecimal outputWeightKg, UUID roastedCoffeeLotId,
                                    BigDecimal roastedRemainingWeightKg) {
    }
}
