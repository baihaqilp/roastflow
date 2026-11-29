package com.flx.porto.roastflow.roasting.service.impl;

import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.model.dto.RecordWeighingRequest;
import com.flx.porto.roastflow.inventory.model.dto.WeighingResponse;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.inventory.service.StockAdjustment;
import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;
import com.flx.porto.roastflow.roasting.model.RoastedCoffeeWeighing;
import com.flx.porto.roastflow.roasting.repository.RoastedCoffeeLotRepository;
import com.flx.porto.roastflow.roasting.repository.RoastedCoffeeWeighingRepository;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flx.porto.roastflow.roasting.model.dto.RoastedCoffeeLotSummary;
import org.springframework.transaction.annotation.Propagation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class RoastedCoffeeLotServiceImpl implements RoastedCoffeeLotService {

    private final RoastedCoffeeLotRepository roastedCoffeeLotRepository;
    private final RoastedCoffeeWeighingRepository roastedCoffeeWeighingRepository;
    private final InventoryService inventoryService;

    public RoastedCoffeeLotServiceImpl(
            RoastedCoffeeLotRepository roastedCoffeeLotRepository,
            RoastedCoffeeWeighingRepository roastedCoffeeWeighingRepository,
            InventoryService inventoryService
    ) {
        this.roastedCoffeeLotRepository = roastedCoffeeLotRepository;
        this.roastedCoffeeWeighingRepository = roastedCoffeeWeighingRepository;
        this.inventoryService = inventoryService;
    }

    @Override
    public WeighingResponse recordWeighing(UUID lotId, RecordWeighingRequest request) {

        RoastedCoffeeLot lot = roastedCoffeeLotRepository.findByIdForUpdate(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Roasted coffee lot not found: " + lotId));
        RoastedCoffeeWeighing weighing = roastedCoffeeWeighingRepository.save(
                lot.recordWeighing(request.weighedDate(), request.measuredWeightKg(), request.reason(), request.notes()));

        StockAdjustment.typeFor(weighing.getRecordedWeightKg(), weighing.getMeasuredWeightKg())
                .ifPresent(type -> inventoryService.record(lot.getId(), InventoryLotType.ROASTED_COFFEE, type,
                        weighing.getDifferenceKg().abs(), "ROASTED_COFFEE_WEIGHING", weighing.getId()));

        return weighing.toResponse();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WeighingResponse> findWeighings(UUID lotId) {

        if (!roastedCoffeeLotRepository.existsById(lotId)) {
            throw new ResourceNotFoundException("Roasted coffee lot not found: " + lotId);
        }

        return roastedCoffeeWeighingRepository.findByLotIdOrderByWeighedDateAscCreatedAtAsc(lotId)
                .stream()
                .map(RoastedCoffeeWeighing::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoastedCoffeeLotSummary findSummary(UUID lotId) {
        return roastedCoffeeLotRepository.findById(lotId)
                .map(RoastedCoffeeLotSummary::from)
                .orElseThrow(() -> new ResourceNotFoundException("Roasted coffee lot not found: " + lotId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoastedCoffeeLotSummary> findSummaries(Collection<UUID> lotIds) {
        if (lotIds.isEmpty()) {
            return List.of();
        }
        return roastedCoffeeLotRepository.findAllWithBatchByIdIn(lotIds).stream().map(RoastedCoffeeLotSummary::from).toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public RoastedCoffeeLotSummary consumeForPackaging(UUID lotId, BigDecimal quantityKg, LocalDate packedDate) {
        RoastedCoffeeLot lot = roastedCoffeeLotRepository.findByIdForUpdate(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Roasted coffee lot not found: " + lotId));
        lot.consumeForPackaging(quantityKg, packedDate);
        return RoastedCoffeeLotSummary.from(lot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public RoastedCoffeeLotSummary consumeForSale(UUID lotId, BigDecimal quantityKg, LocalDate saleDate) {
        RoastedCoffeeLot lot = lockLot(lotId);
        lot.consumeForSale(quantityKg, saleDate);
        return RoastedCoffeeLotSummary.from(lot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void returnFromSale(UUID lotId, BigDecimal quantityKg) {
        lockLot(lotId).returnFromSale(quantityKg);
    }

    private RoastedCoffeeLot lockLot(UUID lotId) {
        return roastedCoffeeLotRepository.findByIdForUpdate(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Roasted coffee lot not found: " + lotId));
    }
}
