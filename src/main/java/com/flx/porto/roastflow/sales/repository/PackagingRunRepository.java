package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.PackagingRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PackagingRunRepository extends JpaRepository<PackagingRun, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    @EntityGraph(attributePaths = "product")
    @Query("select p from PackagingRun p")
    Page<PackagingRun> findAllWithProduct(Pageable pageable);

    @EntityGraph(attributePaths = "product")
    @Query("select p from PackagingRun p")
    List<PackagingRun> findAllWithProduct();
}
