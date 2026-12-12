package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.common.PurchaseCommodity;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.Purchase;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CreatePurchaseRequest;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseCostInput;
import com.flx.porto.roastflow.procurement.model.dto.PurchaseResponse;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.repository.PurchaseRepository;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.PurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PurchaseServiceImpl implements PurchaseService {

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseResponse> findByFarmId(UUID farmId) {
        if (!farmRepository.existsById(farmId)) {
            throw new ResourceNotFoundException("Farm not found: " + farmId);
        }
        return purchaseRepository.findByFarmIdOrderByPurchaseDateAscCreatedAtAscIdAsc(farmId).stream()
                .map(PurchaseResponse::from)
                .toList();
    }

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("purchaseDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final PurchaseRepository purchaseRepository;
    private final SupplierRepository supplierRepository;
    private final FarmRepository farmRepository;
    private final CoffeeVarietyRepository coffeeVarietyRepository;

    public PurchaseServiceImpl(
            PurchaseRepository purchaseRepository,
            SupplierRepository supplierRepository,
            FarmRepository farmRepository,
            CoffeeVarietyRepository coffeeVarietyRepository
    ) {
        this.purchaseRepository = purchaseRepository;
        this.supplierRepository = supplierRepository;
        this.farmRepository = farmRepository;
        this.coffeeVarietyRepository = coffeeVarietyRepository;
    }

    @Override
    public PurchaseResponse create(CreatePurchaseRequest request) {

        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Supplier not found: " + request.supplierId()
                        )
                );

        Farm farm = farmRepository.findById(request.farmId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Farm not found: " + request.farmId()
                        )
                );

        CoffeeVariety variety =
                coffeeVarietyRepository.findById(request.varietyId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Coffee variety not found: "
                                                + request.varietyId()
                                )
                        );

        Purchase purchase = new Purchase(
                supplier,
                farm,
                variety,
                request.purchaseDate(),
                request.pricePerKg(),
                request.totalWeightKg(),
                request.commodityOrDefault()
        );

        Purchase savedPurchase =
                purchaseRepository.save(purchase);

        return PurchaseResponse.from(savedPurchase);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PurchaseResponse> findAll(PageQuery query) {
        return PageResponse.of(purchaseRepository.findAllWithDetails(query.toPageable(LIST_ORDER)), PurchaseResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseResponse findById(UUID id) {

        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Purchase not found: " + id
                        )
                );

        return PurchaseResponse.from(purchase);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Purchase lockGreenBeanPurchaseForAllocation(UUID purchaseId) {

        Purchase purchase = purchaseRepository.findByIdForUpdate(purchaseId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Purchase not found: " + purchaseId
                        )
                );

        purchase.ensureCommodity(PurchaseCommodity.GREEN_BEAN);

        return purchase;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseCostInput> findCostInputs() {
        return purchaseRepository.findAllWithSupplier().stream().map(PurchaseCostInput::from).toList();
    }
}
