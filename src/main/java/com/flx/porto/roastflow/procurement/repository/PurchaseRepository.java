package com.flx.porto.roastflow.procurement.repository;

import com.flx.porto.roastflow.procurement.model.Purchase;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {

    // Serializes cherry lot creation per purchase so the allocation sum cannot be read stale.
    // Fail after 3 s instead of waiting indefinitely; surfaced as 409 so the client can retry.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select p from Purchase p where p.id = :id")
    Optional<Purchase> findByIdForUpdate(@Param("id") UUID id);

    // The list response shows supplier, farm and variety names; fetching them lazily costs three queries per row.
    @EntityGraph(attributePaths = {"supplier", "farm", "variety"})
    @Query("select p from Purchase p")
    Page<Purchase> findAllWithDetails(Pageable pageable);

    @EntityGraph(attributePaths = {"supplier", "farm", "variety"})
    List<Purchase> findByFarmIdOrderByPurchaseDateAscCreatedAtAscIdAsc(UUID farmId);

    @Query("select p from Purchase p join fetch p.supplier")
    List<Purchase> findAllWithSupplier();
}
