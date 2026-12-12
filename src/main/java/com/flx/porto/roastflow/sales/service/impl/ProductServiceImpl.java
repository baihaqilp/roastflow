package com.flx.porto.roastflow.sales.service.impl;

import com.flx.porto.roastflow.common.exception.DuplicateResourceException;
import com.flx.porto.roastflow.common.exception.ResourceNotFoundException;
import com.flx.porto.roastflow.common.pagination.PageQuery;
import com.flx.porto.roastflow.common.pagination.PageResponse;
import com.flx.porto.roastflow.sales.model.Product;
import com.flx.porto.roastflow.sales.model.dto.CreateProductRequest;
import com.flx.porto.roastflow.sales.model.dto.ProductResponse;
import com.flx.porto.roastflow.sales.model.dto.UpdateProductRequest;
import com.flx.porto.roastflow.sales.repository.ProductRepository;
import com.flx.porto.roastflow.sales.service.ProductService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class ProductServiceImpl implements ProductService {

    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("active"), Sort.Order.asc("name"), Sort.Order.asc("id"));

    private final ProductRepository productRepository;

    public ProductServiceImpl(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public ProductResponse create(CreateProductRequest request) {
        if (productRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new DuplicateResourceException("Product already exists: " + request.name().trim());
        }
        return ProductResponse.from(productRepository.save(
                new Product(request.name(), request.netWeightG(), request.grind(), request.price(), request.packagingCostPerPcs())));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> findAll(PageQuery query) {
        return PageResponse.of(productRepository.findAll(query.toPageable(LIST_ORDER)), ProductResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse findById(UUID id) {
        return ProductResponse.from(product(id));
    }

    @Override
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product product = product(id);
        product.update(request.price(), request.active(),
                request.packagingCostPerPcs() == null ? product.getPackagingCostPerPcs() : request.packagingCostPerPcs());
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    private Product product(UUID id) {
        return productRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }
}
