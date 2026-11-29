package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.model.Farm;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface FarmRepository extends JpaRepository<Farm, UUID> {

    boolean existsByNameIgnoreCase(String name);

    // Spring Data escapes % and _ in Containing, so typed text is matched literally.
    Page<Farm> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
