package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import com.flx.porto.roastflow.procurement.model.dto.CoffeeVarietyResponse;
import com.flx.porto.roastflow.procurement.model.dto.CreateCoffeeVarietyRequest;
import com.flx.porto.roastflow.procurement.repository.CoffeeVarietyRepository;
import com.flx.porto.roastflow.procurement.service.CoffeeVarietyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class CoffeeVarietyServiceImpl implements CoffeeVarietyService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final CoffeeVarietyRepository coffeeVarietyRepository;

    public CoffeeVarietyServiceImpl(
            CoffeeVarietyRepository coffeeVarietyRepository
    ) {
        this.coffeeVarietyRepository = coffeeVarietyRepository;
    }

    @Override
    public CoffeeVarietyResponse create(CreateCoffeeVarietyRequest request) {

        if (coffeeVarietyRepository.existsByNameIgnoreCase(request.name())) {
            throw new DuplicateResourceException(
                    "Coffee variety already exists: " + request.name()
            );
        }

        CoffeeVariety coffeeVariety =
                new CoffeeVariety(request.name());

        CoffeeVariety saved =
                coffeeVarietyRepository.save(coffeeVariety);

        return CoffeeVarietyResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CoffeeVarietyResponse> findAll(PageQuery query) {
        return findAll(query, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CoffeeVarietyResponse> findAll(PageQuery query, String nameContains) {
        var pageable = query.toPageable(LIST_ORDER);
        var page = nameContains == null || nameContains.isBlank()
                ? coffeeVarietyRepository.findAll(pageable)
                : coffeeVarietyRepository.findByNameContainingIgnoreCase(nameContains.trim(), pageable);
        return PageResponse.of(page, CoffeeVarietyResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CoffeeVarietyResponse findById(UUID id) {

        CoffeeVariety coffeeVariety =
                coffeeVarietyRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Coffee variety not found: " + id
                                )
                        );

        return CoffeeVarietyResponse.from(coffeeVariety);
    }
}