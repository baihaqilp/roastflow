package com.flx.porto.roastflow.greenbean.service;

import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanCostInputs;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.DisposeGreenBeanRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanDispositionResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanSortingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanTraceResponse;
import com.flx.porto.roastflow.greenbean.model.dto.SortGreenBeanLotRequest;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Collection;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanForwardTrace;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import java.util.UUID;

public interface GreenBeanLotService {

    PageResponse<GreenBeanLotResponse> findAll(PageQuery query);

    // Null grade or status means no filter on it, e.g. GOOD + AVAILABLE lists what can be roasted.
    PageResponse<GreenBeanLotResponse> findAll(PageQuery query, GreenBeanGrade grade, GreenBeanLotStatus status);

    GreenBeanLotResponse findById(UUID id);

    GreenBeanTraceResponse trace(UUID id);

    GreenBeanLotResponse createFromPurchase(CreateGreenBeanLotRequest request);

    // The caller holds the lock on the completed batch and records the inventory ledger entry.
    GreenBeanLot createFromProcessingBatch(
            ProcessingBatch completedBatch,
            String lotCode,
            LocalDate hullingDate
    );

    GreenBeanSortingResponse sort(UUID lotId, SortGreenBeanLotRequest request);

    // Locks the GOOD lot and decreases it; the caller records the inventory ledger entry.
    GreenBeanLot consumeForRoasting(UUID lotId, BigDecimal quantityKg, LocalDate roastDate);

    // Locks the lot inside the caller's transaction; the caller writes the ledger entry (ADR-031).
    GreenBeanLotResponse consumeForSale(UUID lotId, BigDecimal quantityKg, LocalDate saleDate);

    void returnFromSale(UUID lotId, BigDecimal quantityKg);

    List<GreenBeanLotResponse> findByIds(Collection<UUID> ids);

    List<GreenBeanSortingResponse> findSortings(UUID lotId);

    GreenBeanDispositionResponse dispose(UUID lotId, DisposeGreenBeanRequest request);

    WeighingResponse recordWeighing(UUID lotId, RecordWeighingRequest request);

    List<WeighingResponse> findWeighings(UUID lotId);

    List<GreenBeanDispositionResponse> findDispositions(UUID lotId);

    // Lots that entered stock from these batches or direct purchases, plus every sorting, child lot and disposition below them.
    GreenBeanForwardTrace traceForward(Collection<UUID> processingBatchIds, Collection<UUID> purchaseIds);

    // Every lot and sorting with only the ids and weights costing needs (ADR-033).
    GreenBeanCostInputs findCostInputs();
}
