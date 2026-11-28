package com.flx.porto.roastflow.greenbean.service.impl;

import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import com.flx.porto.roastflow.greenbean.model.dto.CreateGreenBeanLotRequest;
import com.flx.porto.roastflow.greenbean.model.dto.GreenBeanLotResponse;
import com.flx.porto.roastflow.greenbean.repository.GreenBeanLotRepository;
import com.flx.porto.roastflow.greenbean.service.GreenBeanLotService;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class GreenBeanLotServiceImpl implements GreenBeanLotService {

    private final GreenBeanLotRepository greenBeanLotRepository;
    private final PurchaseService purchaseService;
    private final InventoryService inventoryService;

    public GreenBeanLotServiceImpl(
            GreenBeanLotRepository greenBeanLotRepository,
            PurchaseService purchaseService,
            InventoryService inventoryService
    ) {
        this.greenBeanLotRepository = greenBeanLotRepository;
        this.purchaseService = purchaseService;
        this.inventoryService = inventoryService;
    }

    @Override
    public GreenBeanLotResponse createFromPurchase(CreateGreenBeanLotRequest request) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(request.lotCode())) {
            throw new DuplicateResourceException(
                    "Green bean lot already exists: " + request.lotCode()
            );
        }

        Purchase purchase = purchaseService.lockGreenBeanPurchaseForAllocation(request.purchaseId());
        purchase.ensureCanAllocate(
                greenBeanLotRepository.sumInitialWeightKgByPurchaseId(purchase.getId()),
                request.initialWeightKg()
        );

        GreenBeanLot saved = greenBeanLotRepository.save(new GreenBeanLot(
                purchase,
                request.lotCode(),
                request.initialWeightKg(),
                request.processingMethod(),
                request.hullingDate()
        ));

        inventoryService.record(
                saved.getId(),
                InventoryLotType.GREEN_BEAN,
                InventoryTransactionType.IN,
                saved.getInitialWeightKg(),
                "PURCHASE",
                purchase.getId()
        );

        return GreenBeanLotResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GreenBeanLotResponse> findAll() {
        return greenBeanLotRepository.findAll()
                .stream()
                .map(GreenBeanLotResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GreenBeanLotResponse findById(UUID id) {
        GreenBeanLot lot = greenBeanLotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Green bean lot not found: " + id
                ));

        return GreenBeanLotResponse.from(lot);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public GreenBeanLot createFromProcessingBatch(
            ProcessingBatch completedBatch,
            String lotCode,
            LocalDate hullingDate
    ) {

        if (greenBeanLotRepository.existsByLotCodeIgnoreCase(lotCode)) {
            throw new DuplicateResourceException(
                    "Green bean lot already exists: " + lotCode
            );
        }

        return greenBeanLotRepository.save(
                new GreenBeanLot(completedBatch, lotCode, hullingDate)
        );
    }
}
