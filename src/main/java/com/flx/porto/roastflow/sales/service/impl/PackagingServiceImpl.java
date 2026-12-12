package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.sales.model.dto.PackagingCostInput;
import com.flx.porto.roastflow.codeformat.common.CodeType;
import com.flx.porto.roastflow.codeformat.service.CodeFormatService;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.inventory.common.InventoryLotType;
import com.flx.porto.roastflow.inventory.common.InventoryTransactionType;
import com.flx.porto.roastflow.inventory.service.InventoryService;
import com.flx.porto.roastflow.roasting.model.dto.RoastedCoffeeLotSummary;
import com.flx.porto.roastflow.roasting.service.RoastedCoffeeLotService;
import com.flx.porto.roastflow.sales.model.PackagingRun;
import com.flx.porto.roastflow.sales.model.Product;
import com.flx.porto.roastflow.sales.model.dto.CreatePackagingRunRequest;
import com.flx.porto.roastflow.sales.model.dto.PackableProductResponse;
import com.flx.porto.roastflow.sales.model.dto.PackagingRunResponse;
import com.flx.porto.roastflow.sales.repository.PackagingRunRepository;
import com.flx.porto.roastflow.sales.repository.ProductRepository;
import com.flx.porto.roastflow.sales.service.PackagingService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class PackagingServiceImpl implements PackagingService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("packedDate"), Sort.Order.desc("createdAt"), Sort.Order.asc("id"));
    private static final String REFERENCE = "PACKAGING_RUN";

    private final PackagingRunRepository packagingRunRepository;
    private final ProductRepository productRepository;
    private final RoastedCoffeeLotService roastedCoffeeLotService;
    private final InventoryService inventoryService;
    private final CodeFormatService codeFormatService;

    public PackagingServiceImpl(
            PackagingRunRepository packagingRunRepository,
            ProductRepository productRepository,
            RoastedCoffeeLotService roastedCoffeeLotService,
            InventoryService inventoryService,
            CodeFormatService codeFormatService
    ) {
        this.packagingRunRepository = packagingRunRepository;
        this.productRepository = productRepository;
        this.roastedCoffeeLotService = roastedCoffeeLotService;
        this.inventoryService = inventoryService;
        this.codeFormatService = codeFormatService;
    }

    // Roasted coffee out, packed pieces in, and both ledger entries commit or roll back together.
    @Override
    public PackagingRunResponse create(CreatePackagingRunRequest request) {
        String manualCode = request.code() == null ? "" : request.code().trim();
        if (!manualCode.isEmpty() && packagingRunRepository.existsByCodeIgnoreCase(manualCode)) {
            throw new DuplicateResourceException("Packaging run already exists: " + manualCode);
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + request.productId()));

        RoastedCoffeeLotSummary roastedLot = roastedCoffeeLotService.consumeForPackaging(
                request.roastedCoffeeLotId(), request.roastedUsedKg(), request.packedDate());

        String code = manualCode.isEmpty()
                ? codeFormatService.generate(CodeType.PACKAGING_RUN, request.packedDate(), Map.of(), packagingRunRepository::existsByCodeIgnoreCase)
                : manualCode;
        PackagingRun run = packagingRunRepository.save(new PackagingRun(
                code, product, roastedLot.id(), request.packedDate(), request.pcs(), request.roastedUsedKg()));

        inventoryService.record(roastedLot.id(), InventoryLotType.ROASTED_COFFEE, InventoryTransactionType.OUT_PACKAGING,
                run.getRoastedUsedKg(), REFERENCE, run.getId());
        inventoryService.record(run.getId(), InventoryLotType.PACKAGED_COFFEE, InventoryTransactionType.IN,
                run.getPackedWeightKg(), REFERENCE, run.getId());

        return PackagingRunResponse.from(run, roastedLot.batchCode());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PackagingRunResponse> findAll(PageQuery query) {
        Page<PackagingRun> page = packagingRunRepository.findAllWithProduct(query.toPageable(LIST_ORDER));
        Map<UUID, String> batchCodes = roastedCoffeeLotService
                .findSummaries(page.getContent().stream().map(PackagingRun::getRoastedCoffeeLotId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(RoastedCoffeeLotSummary::id, RoastedCoffeeLotSummary::batchCode));
        return PageResponse.of(page, run -> PackagingRunResponse.from(run, batchCodes.get(run.getRoastedCoffeeLotId())));
    }

    @Override
    @Transactional(readOnly = true)
    public PackagingRunResponse findById(UUID id) {
        PackagingRun run = packagingRunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Packaging run not found: " + id));
        return PackagingRunResponse.from(run, roastedCoffeeLotService.findSummary(run.getRoastedCoffeeLotId()).batchCode());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PackableProductResponse> findPackableProducts() {
        return productRepository.findByActiveTrueOrderByNameAscIdAsc().stream().map(PackableProductResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PackagingCostInput> findCostInputs() {
        return packagingRunRepository.findAllWithProduct().stream().map(PackagingCostInput::from).toList();
    }
}
