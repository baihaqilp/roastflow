package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.model.CoffeeVariety;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface CoffeeVarietyRepository extends JpaRepository<CoffeeVariety, UUID> {

    boolean existsByNameIgnoreCase(String name);

    // Spring Data escapes % and _ in Containing, so typed text is matched literally.
    Page<CoffeeVariety> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
