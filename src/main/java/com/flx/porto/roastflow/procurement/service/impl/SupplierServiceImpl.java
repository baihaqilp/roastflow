package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.model.Supplier;
import com.flx.porto.roastflow.procurement.model.dto.CreateSupplierRequest;
import com.flx.porto.roastflow.procurement.model.dto.SupplierResponse;
import com.flx.porto.roastflow.procurement.repository.SupplierRepository;
import com.flx.porto.roastflow.procurement.service.SupplierService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@Transactional
public class SupplierServiceImpl implements SupplierService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final SupplierRepository supplierRepository;

    public SupplierServiceImpl(SupplierRepository supplierRepository) {
        this.supplierRepository = supplierRepository;
    }

    @Override
    public SupplierResponse create(CreateSupplierRequest request) {

        if (supplierRepository.existsByNameIgnoreCase(request.name())){
            throw new DuplicateResourceException(
                    "Supplier already exists: " + request.name()
            );
        }

        Supplier supplier = new Supplier(
                request.name(),
                request.phone(),
                request.address()
        );

        Supplier savedSupplier = supplierRepository.save(supplier);
        return SupplierResponse.from(savedSupplier);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> findAll(PageQuery query) {
        return findAll(query, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> findAll(PageQuery query, String nameContains) {
        var pageable = query.toPageable(LIST_ORDER);
        var page = nameContains == null || nameContains.isBlank()
                ? supplierRepository.findAll(pageable)
                : supplierRepository.findByNameContainingIgnoreCase(nameContains.trim(), pageable);
        return PageResponse.of(page, SupplierResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierResponse findById(UUID id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() ->
                            new ResourceNotFoundException("Supplier not found: "+ id)
                        );
        return SupplierResponse.from(supplier);
    }
}
