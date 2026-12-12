package com.flx.porto.roastflow.procurement.service;

import com.flx.porto.roastflow.procurement.model.dto.CherryLotCostInput;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import java.util.UUID;

public interface CherryLotService {

    List<CherryLotCostInput> findCostInputs();

    CherryLotResponse create(CreateCherryLotRequest request);

    PageResponse<CherryLotResponse> findAll(PageQuery query);

    // Null status means no filter; AVAILABLE lists what a new processing batch can draw from.
    PageResponse<CherryLotResponse> findAll(PageQuery query, CherryLotStatus status);

    CherryLotResponse findById(UUID id);

    // Locks the lot and decreases its stock; the caller records the inventory ledger entry.
    CherryLot consumeForProcessing(UUID cherryLotId, BigDecimal quantityKg, LocalDate processingStartDate);

    // Reverses consumeForProcessing for a batch canceled before processing began; caller records the ledger entry.
    CherryLot returnFromCanceledProcessing(UUID cherryLotId, BigDecimal quantityKg);

    List<CherryLotResponse> findByPurchaseIds(Collection<UUID> purchaseIds);
}
