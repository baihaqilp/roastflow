package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import com.flx.porto.roastflow.greenbean.common.GreenBeanGrade;
import com.flx.porto.roastflow.greenbean.common.GreenBeanLotStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface GreenBeanLotRepository
        extends JpaRepository<GreenBeanLot, UUID> {

    boolean existsByLotCodeIgnoreCase(String lotCode);

    // Fail after 3 s instead of waiting indefinitely; surfaced as 409 so the client can retry.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select g from GreenBeanLot g where g.id = :id")
    Optional<GreenBeanLot> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByProcessingBatchId(UUID processingBatchId);

    List<GreenBeanLot> findBySourceSortingId(UUID sourceSortingId);

    @Query("select coalesce(sum(g.initialWeightKg), 0) from GreenBeanLot g where g.purchase.id = :purchaseId")
    BigDecimal sumInitialWeightKgByPurchaseId(@Param("purchaseId") UUID purchaseId);

    @Query("""
            select g from GreenBeanLot g
            where g.processingBatch.id in :processingBatchIds or g.purchase.id in :purchaseIds
            order by g.createdAt, g.id""")
    List<GreenBeanLot> findEnteringStockFrom(@Param("processingBatchIds") Collection<UUID> processingBatchIds,
                                             @Param("purchaseIds") Collection<UUID> purchaseIds);

    List<GreenBeanLot> findBySourceSortingIdInOrderByCreatedAtAscIdAsc(Collection<UUID> sourceSortingIds);

    @Query("""
            select g from GreenBeanLot g
            where (:grade is null or g.grade = :grade) and (:status is null or g.status = :status)""")
    Page<GreenBeanLot> findAllFiltered(@Param("grade") GreenBeanGrade grade, @Param("status") GreenBeanLotStatus status,
                                       Pageable pageable);
}
