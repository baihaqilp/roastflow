package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.model.CherryLot;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import com.flx.porto.roastflow.procurement.common.CherryLotStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface CherryLotRepository extends JpaRepository<CherryLot, UUID> {

    boolean existsByLotCodeIgnoreCase(String lotCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    // Fail after 3 s instead of waiting indefinitely; surfaced as 409 so the client can retry.
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select c from CherryLot c where c.id = :id")
    Optional<CherryLot> findByIdForUpdate(@Param("id") UUID id);

    @Query("select coalesce(sum(c.initialWeightKg), 0) from CherryLot c where c.purchase.id = :purchaseId")
    BigDecimal sumInitialWeightKgByPurchaseId(@Param("purchaseId") UUID purchaseId);

    List<CherryLot> findByPurchaseIdInOrderByCreatedAtAscIdAsc(Collection<UUID> purchaseIds);

    @Query("select c from CherryLot c where (:status is null or c.status = :status)")
    Page<CherryLot> findAllFiltered(@Param("status") CherryLotStatus status, Pageable pageable);
}
