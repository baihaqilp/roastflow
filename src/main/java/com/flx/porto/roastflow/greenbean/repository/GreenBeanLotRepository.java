package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.UUID;

public interface GreenBeanLotRepository
        extends JpaRepository<GreenBeanLot, UUID> {

    boolean existsByLotCodeIgnoreCase(String lotCode);

    boolean existsByProcessingBatchId(UUID processingBatchId);

    @Query("select coalesce(sum(g.initialWeightKg), 0) from GreenBeanLot g where g.purchase.id = :purchaseId")
    BigDecimal sumInitialWeightKgByPurchaseId(@Param("purchaseId") UUID purchaseId);
}
