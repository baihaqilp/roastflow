package com.flx.porto.roastflow.traceability.service.impl;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanForwardTrace;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.processing.model.dto.ProcessingBatchResponse;
import com.flx.porto.roastflow.processing.service.ProcessingBatchService;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.FarmResponse;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import com.flx.porto.roastflow.procurement.service.FarmService;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import com.flx.porto.roastflow.roasting.model.dto.RoastingBatchResponse;
import com.flx.porto.roastflow.roasting.service.RoastingBatchService;
import com.flx.porto.roastflow.traceability.model.dto.FarmForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.ForwardTraceSummary;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.CherryLotNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.DispositionNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.GreenBeanLotNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.ProcessingBatchNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.RoastingBatchNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.SortingNode;
import com.flx.porto.roastflow.traceability.model.dto.PurchaseForwardTraceResponse.ForwardTracedPurchase;
import com.flx.porto.roastflow.traceability.service.ForwardTraceabilityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Read-only: every level is loaded once for all purchases through the owning module's contract, then linked by id.
@Service
@Transactional(readOnly = true)
public class ForwardTraceabilityServiceImpl implements ForwardTraceabilityService {

    private final FarmService farmService;
    private final PurchaseService purchaseService;
    private final CherryLotService cherryLotService;
    private final ProcessingBatchService processingBatchService;
    private final GreenBeanLotService greenBeanLotService;
    private final RoastingBatchService roastingBatchService;

    public ForwardTraceabilityServiceImpl(FarmService farmService, PurchaseService purchaseService,
                                          CherryLotService cherryLotService, ProcessingBatchService processingBatchService,
                                          GreenBeanLotService greenBeanLotService, RoastingBatchService roastingBatchService) {
        this.farmService = farmService;
        this.purchaseService = purchaseService;
        this.cherryLotService = cherryLotService;
        this.processingBatchService = processingBatchService;
        this.greenBeanLotService = greenBeanLotService;
        this.roastingBatchService = roastingBatchService;
    }

    @Override
    public PurchaseForwardTraceResponse tracePurchase(UUID purchaseId) {
        return trace(List.of(purchaseService.findById(purchaseId))).getFirst();
    }

    @Override
    public FarmForwardTraceResponse traceFarm(UUID farmId) {
        FarmResponse farm = farmService.findById(farmId);
        List<PurchaseForwardTraceResponse> purchases = trace(purchaseService.findByFarmId(farmId));
        return new FarmForwardTraceResponse(farm.id(), farm.name(), farm.origin(), purchases,
                combine(purchases.stream().map(PurchaseForwardTraceResponse::summary).toList()));
    }

    private List<PurchaseForwardTraceResponse> trace(List<PurchaseResponse> purchases) {
        List<UUID> purchaseIds = purchases.stream().map(PurchaseResponse::id).toList();
        List<CherryLotResponse> cherryLots = cherryLotService.findByPurchaseIds(purchaseIds);
        List<ProcessingBatchResponse> batches = processingBatchService.findByCherryLotIds(
                cherryLots.stream().map(CherryLotResponse::id).toList());
        GreenBeanForwardTrace greenBean = greenBeanLotService.traceForward(
                batches.stream().map(ProcessingBatchResponse::id).toList(), purchaseIds);
        List<RoastingBatchResponse> roasts = roastingBatchService.findByGreenBeanLotIds(
                greenBean.lots().stream().map(GreenBeanLotResponse::id).toList());

        Tree tree = new Tree(greenBean, roasts);
        Map<UUID, List<ProcessingBatchResponse>> batchesByCherryLot = groupBy(batches, ProcessingBatchResponse::cherryLotId);
        Map<UUID, List<CherryLotResponse>> cherryLotsByPurchase = groupBy(cherryLots, CherryLotResponse::purchaseId);
        Map<UUID, GreenBeanLotResponse> lotByBatch = greenBean.lots().stream().filter(lot -> lot.processingBatchId() != null)
                .collect(Collectors.toMap(GreenBeanLotResponse::processingBatchId, Function.identity()));
        Map<UUID, List<GreenBeanLotResponse>> directLotsByPurchase = groupBy(
                greenBean.lots().stream().filter(lot -> lot.purchaseId() != null).toList(), GreenBeanLotResponse::purchaseId);

        return purchases.stream().map(purchase -> {
            List<CherryLotNode> cherryNodes = cherryLotsByPurchase.getOrDefault(purchase.id(), List.of()).stream()
                    .map(cherry -> new CherryLotNode(cherry.id(), cherry.lotCode(), cherry.initialWeightKg(),
                            cherry.remainingWeightKg(), batchesByCherryLot.getOrDefault(cherry.id(), List.of()).stream()
                            .map(batch -> new ProcessingBatchNode(batch.id(), batch.batchCode(), batch.processingMethod(),
                                    batch.status(), batch.startDate(), batch.inputWeightKg(), batch.outputGreenBeanKg(),
                                    tree.node(lotByBatch.get(batch.id()))))
                            .toList()))
                    .toList();
            List<GreenBeanLotNode> directNodes = directLotsByPurchase.getOrDefault(purchase.id(), List.of()).stream()
                    .map(tree::node).toList();
            List<GreenBeanLotNode> roots = Stream.concat(
                    cherryNodes.stream().flatMap(cherry -> cherry.processingBatches().stream())
                            .map(ProcessingBatchNode::greenBeanLot).filter(Objects::nonNull),
                    directNodes.stream()).toList();
            return new PurchaseForwardTraceResponse(
                    new ForwardTracedPurchase(purchase.id(), purchase.commodity(), purchase.purchaseDate(), purchase.supplierName(),
                            purchase.farmName(), purchase.varietyName(), purchase.totalWeightKg()),
                    cherryNodes, directNodes, summarize(roots));
        }).toList();
    }

    private static ForwardTraceSummary summarize(List<GreenBeanLotNode> roots) {
        List<RoastingBatchNode> roasts = roots.stream().flatMap(ForwardTraceabilityServiceImpl::roastsBelow).toList();
        return new ForwardTraceSummary(
                sum(roots.stream().map(GreenBeanLotNode::initialWeightKg)),
                roasts.size(),
                sum(roasts.stream().map(RoastingBatchNode::outputWeightKg)),
                roasts.stream().map(RoastingBatchNode::batchCode).toList());
    }

    private static Stream<RoastingBatchNode> roastsBelow(GreenBeanLotNode lot) {
        return Stream.concat(lot.roastingBatches().stream(), lot.sortings().stream()
                .flatMap(sorting -> Stream.of(sorting.goodLot(), sorting.defectLot()))
                .filter(Objects::nonNull)
                .flatMap(ForwardTraceabilityServiceImpl::roastsBelow));
    }

    private static ForwardTraceSummary combine(List<ForwardTraceSummary> summaries) {
        return new ForwardTraceSummary(
                sum(summaries.stream().map(ForwardTraceSummary::greenBeanIntoStockKg)),
                summaries.stream().mapToInt(ForwardTraceSummary::roastingBatchCount).sum(),
                sum(summaries.stream().map(ForwardTraceSummary::roastedOutputKg)),
                summaries.stream().flatMap(summary -> summary.roastingBatchCodes().stream()).toList());
    }

    private static BigDecimal sum(Stream<BigDecimal> values) {
        return values.reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static <T> Map<UUID, List<T>> groupBy(List<T> items, Function<T, UUID> key) {
        return items.stream().collect(Collectors.groupingBy(key));
    }

    // Builds green bean lot nodes from the flat lists; a lot appears once because every lot has exactly one source.
    private static final class Tree {

        private final Map<UUID, GreenBeanLotResponse> lots;
        private final Map<UUID, List<GreenBeanSortingResponse>> sortingsByLot;
        private final Map<UUID, List<GreenBeanDispositionResponse>> dispositionsByLot;
        private final Map<UUID, List<RoastingBatchResponse>> roastsByLot;

        private Tree(GreenBeanForwardTrace greenBean, List<RoastingBatchResponse> roasts) {
            this.lots = greenBean.lots().stream().collect(Collectors.toMap(GreenBeanLotResponse::id, Function.identity()));
            this.sortingsByLot = groupBy(greenBean.sortings(), GreenBeanSortingResponse::sourceLotId);
            this.dispositionsByLot = groupBy(greenBean.dispositions(), GreenBeanDispositionResponse::greenBeanLotId);
            this.roastsByLot = groupBy(roasts, RoastingBatchResponse::greenBeanLotId);
        }

        private GreenBeanLotNode node(GreenBeanLotResponse lot) {
            if (lot == null) {
                return null;
            }
            return new GreenBeanLotNode(lot.id(), lot.lotCode(), lot.grade(), lot.initialWeightKg(), lot.remainingWeightKg(),
                    sortingsByLot.getOrDefault(lot.id(), List.of()).stream()
                            .map(sorting -> new SortingNode(sorting.id(), sorting.sortedDate(), sorting.inputWeightKg(),
                                    sorting.goodWeightKg(), sorting.defectWeightKg(), sorting.unaccountedWeightKg(),
                                    node(lots.get(sorting.goodLotId())), node(lots.get(sorting.defectLotId()))))
                            .toList(),
                    dispositionsByLot.getOrDefault(lot.id(), List.of()).stream()
                            .map(disposition -> new DispositionNode(disposition.id(), disposition.dispositionType(),
                                    disposition.dispositionDate(), disposition.weightKg()))
                            .toList(),
                    roastsByLot.getOrDefault(lot.id(), List.of()).stream()
                            .map(roast -> new RoastingBatchNode(roast.id(), roast.batchCode(), roast.roastDate(),
                                    roast.roastLevel(), roast.inputWeightKg(), roast.outputWeightKg(),
                                    roast.roastedCoffeeLotId(), roast.roastedRemainingWeightKg()))
                            .toList());
        }
    }
}
