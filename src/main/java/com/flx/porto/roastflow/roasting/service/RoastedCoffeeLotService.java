package com.flx.porto.roastflow.roasting.service;

import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.roasting.model.dto.RoastedCoffeeLotSummary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RoastedCoffeeLotService {

    WeighingResponse recordWeighing(UUID lotId, RecordWeighingRequest request);

    List<WeighingResponse> findWeighings(UUID lotId);

    RoastedCoffeeLotSummary findSummary(UUID lotId);

    List<RoastedCoffeeLotSummary> findSummaries(Collection<UUID> lotIds);

    // Locks the lot and takes the coffee out inside the caller's transaction; the caller writes the ledger entry.
    RoastedCoffeeLotSummary consumeForPackaging(UUID lotId, BigDecimal quantityKg, LocalDate packedDate);

    RoastedCoffeeLotSummary consumeForSale(UUID lotId, BigDecimal quantityKg, LocalDate saleDate);

    void returnFromSale(UUID lotId, BigDecimal quantityKg);
}
