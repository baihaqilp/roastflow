package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.model.CherryLot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface CherryLotRepository extends JpaRepository<CherryLot, UUID> {

    boolean existsByLotCodeIgnoreCase(String lotCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CherryLot c where c.id = :id")
    Optional<CherryLot> findByIdForUpdate(@Param("id") UUID id);

    @Query("select coalesce(sum(c.initialWeightKg), 0) from CherryLot c where c.purchase.id = :purchaseId")
    BigDecimal sumInitialWeightKgByPurchaseId(@Param("purchaseId") UUID purchaseId);
}