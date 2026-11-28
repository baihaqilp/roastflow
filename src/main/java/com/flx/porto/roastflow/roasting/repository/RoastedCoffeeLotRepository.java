package com.flx.porto.roastflow.roasting.repository;

import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RoastedCoffeeLotRepository extends JpaRepository<RoastedCoffeeLot, UUID> {

    Optional<RoastedCoffeeLot> findByRoastingBatchId(UUID roastingBatchId);
}
