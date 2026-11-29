package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.PackagingRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PackagingRunRepository extends JpaRepository<PackagingRun, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    @EntityGraph(attributePaths = "product")
    @Query("select p from PackagingRun p")
    Page<PackagingRun> findAllWithProduct(Pageable pageable);

    @EntityGraph(attributePaths = "product")
    @Query("select p from PackagingRun p")
    List<PackagingRun> findAllWithProduct();

    // Oldest packed first (FIFO). Every sale locks one product's runs in this same order, so two sales never wait on each other.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select p from PackagingRun p where p.product.id = :productId and p.status = com.flx.porto.roastflow.sales.common.PackagingRunStatus.AVAILABLE"
            + " order by p.packedDate, p.createdAt, p.id")
    List<PackagingRun> lockAvailableByProduct(@Param("productId") UUID productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select p from PackagingRun p where p.id = :id")
    Optional<PackagingRun> findByIdForUpdate(@Param("id") UUID id);

    // Same FIFO order as a sale, so returning pieces on cancel and selling them never lock in opposite orders.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select p from PackagingRun p where p.id in :ids order by p.packedDate, p.createdAt, p.id")
    List<PackagingRun> lockByIds(@Param("ids") java.util.Collection<UUID> ids);

    @Query("select p.product.id as productId, sum(p.remainingPcs) as pcs from PackagingRun p"
            + " where p.status = com.flx.porto.roastflow.sales.common.PackagingRunStatus.AVAILABLE group by p.product.id")
    List<AvailablePcs> sumAvailablePcsByProduct();

    interface AvailablePcs {
        UUID getProductId();

        Long getPcs();
    }
}
