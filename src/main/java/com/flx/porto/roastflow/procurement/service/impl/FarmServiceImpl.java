package com.flx.porto.roastflow.procurement.service.impl;

import org.springframework.data.domain.Sort;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.procurement.model.Farm;
import com.flx.porto.roastflow.procurement.model.dto.CreateFarmRequest;
import com.flx.porto.roastflow.procurement.model.dto.FarmResponse;
import com.flx.porto.roastflow.procurement.repository.FarmRepository;
import com.flx.porto.roastflow.procurement.service.FarmService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class FarmServiceImpl implements FarmService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final FarmRepository farmRepository;

    public FarmServiceImpl(FarmRepository farmRepository) {
        this.farmRepository = farmRepository;
    }

    @Override
    public FarmResponse create(CreateFarmRequest request) {

        if (farmRepository.existsByNameIgnoreCase(request.name())){
            throw new DuplicateResourceException(
                    "Farm already exists: " + request.name()
            );
        }

        Farm farm = new Farm(
                request.name(),
                request.origin()
        );

        Farm savedFarm = farmRepository.save(farm);

        return FarmResponse.from(savedFarm);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FarmResponse> findAll(PageQuery query) {
        return findAll(query, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FarmResponse> findAll(PageQuery query, String nameContains) {
        var pageable = query.toPageable(LIST_ORDER);
        var page = nameContains == null || nameContains.isBlank()
                ? farmRepository.findAll(pageable)
                : farmRepository.findByNameContainingIgnoreCase(nameContains.trim(), pageable);
        return PageResponse.of(page, FarmResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public FarmResponse findById(UUID id) {

        Farm farm = farmRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Farm not found: "+ id
                        ));
        return FarmResponse.from(farm);
    }
}
