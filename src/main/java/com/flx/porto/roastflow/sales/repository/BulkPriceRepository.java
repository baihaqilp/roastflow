package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.BulkPrice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BulkPriceRepository extends JpaRepository<BulkPrice, UUID> {

    Optional<BulkPrice> findByGreenBeanLotId(UUID greenBeanLotId);

    Optional<BulkPrice> findByRoastedCoffeeLotId(UUID roastedCoffeeLotId);
}
