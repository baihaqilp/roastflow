package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    boolean existsByNameIgnoreCase(String name);

    List<Product> findByActiveTrueOrderByNameAscIdAsc();
}
