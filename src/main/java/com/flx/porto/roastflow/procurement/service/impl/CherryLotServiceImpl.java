package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CherryLot;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.dto.CherryLotResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCherryLotRequest;
import com.flx.porto.roastflow.procurement.repository.CherryLotRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.service.CherryLotService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import java.util.UUID;

@Service
@Transactional
public class CherryLotServiceImpl implements CherryLotService {

    @Override
    @Transactional(readOnly = true)
    public List<CherryLotResponse> findByPurchaseIds(Collection<UUID> purchaseIds) {
        if (purchaseIds.isEmpty()) {
            return List.of();
        }
        return cherryLotRepository.findByPurchaseIdInOrderByCreatedAtAscIdAsc(purchaseIds).stream()
                .map(CherryLotResponse::from)
                .toList();
    }

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final CherryLotRepository cherryLotRepository;
    private final PurchaseRepository purchaseRepository;
    private final InventoryService inventoryService;

    public CherryLotServiceImpl(
            CherryLotRepository cherryLotRepository,
            PurchaseRepository purchaseRepository,
            InventoryService inventoryService
    ) {
        this.cherryLotRepository = cherryLotRepository;
        this.purchaseRepository = purchaseRepository;
        this.inventoryService = inventoryService;
    }

    @Override
    public CherryLotResponse create(CreateCherryLotRequest request) {

        if (cherryLotRepository.existsByLotCodeIgnoreCase(request.lotCode())) {
            throw new DuplicateResourceException(
                    "Cherry lot with code '" + request.lotCode() + "' already exists"
            );
        }

        Purchase purchase = purchaseRepository.findByIdForUpdate(request.purchaseId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Purchase not found with id: " + request.purchaseId()
                        )
                );

        purchase.ensureCommodity(PurchaseCommodity.CHERRY);
        purchase.ensureCanAllocate(
                cherryLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId()),
                request.initialWeightKg()
        );

        CherryLot cherryLot = new CherryLot(
                purchase,
                request.lotCode(),
                request.initialWeightKg()
        );

        CherryLot saved = cherryLotRepository.save(cherryLot);

        // The purchase is the business event that brings the cherry into stock.
        inventoryService.record(
                saved.getId(),
                InventoryLotType.CHERRY,
                InventoryTransactionType.IN,
                saved.getInitialWeightKg(),
                "PURCHASE",
                purchase.getId()
        );

        return CherryLotResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CherryLotResponse> findAll(PageQuery query) {
        return findAll(query, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CherryLotResponse> findAll(PageQuery query, CherryLotStatus status) {
        return PageResponse.of(cherryLotRepository.findAllFiltered(status, query.toPageable(LIST_ORDER)), CherryLotResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CherryLotResponse findById(UUID id) {
        CherryLot cherryLot = cherryLotRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cherry lot not found with id: " + id
                        )
                );

        return CherryLotResponse.from(cherryLot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public CherryLot consumeForProcessing(UUID cherryLotId, BigDecimal quantityKg, LocalDate processingStartDate) {

        CherryLot cherryLot = cherryLotRepository.findByIdForUpdate(cherryLotId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cherry lot not found: " + cherryLotId
                        )
                );

        cherryLot.ensureProcessableOn(processingStartDate);

        if (quantityKg.compareTo(cherryLot.getRemainingWeightKg()) > 0) {
            throw new BusinessRuleViolationException(
                    "Input weight exceeds remaining cherry lot weight"
            );
        }

        cherryLot.decreaseRemainingWeight(quantityKg);

        return cherryLotRepository.save(cherryLot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public CherryLot returnFromCanceledProcessing(UUID cherryLotId, BigDecimal quantityKg) {

        CherryLot cherryLot = cherryLotRepository.findByIdForUpdate(cherryLotId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cherry lot not found: " + cherryLotId
                        )
                );

        cherryLot.returnUnprocessedWeight(quantityKg);

        return cherryLotRepository.save(cherryLot);
    }
}
