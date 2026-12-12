package com.flx.porto.roastflow.roasting.repository;

import com.flx.porto.roastflow.roasting.model.RoastedCoffeeLot;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoastedCoffeeLotRepository extends JpaRepository<RoastedCoffeeLot, UUID> {

    Optional<RoastedCoffeeLot> findByRoastingBatchId(UUID roastingBatchId);

    List<RoastedCoffeeLot> findByRoastingBatchIdIn(Collection<UUID> roastingBatchIds);

    // One query with the batch, so summaries for a page of packaging runs do not load batches one by one.
    @Query("select r from RoastedCoffeeLot r join fetch r.roastingBatch")
    List<RoastedCoffeeLot> findAllWithBatch();

    @Query("select r from RoastedCoffeeLot r join fetch r.roastingBatch where r.id in :ids")
    List<RoastedCoffeeLot> findAllWithBatchByIdIn(@Param("ids") Collection<UUID> ids);

    // Fail after 3 s instead of waiting indefinitely; surfaced as 409 so the client can retry.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select r from RoastedCoffeeLot r where r.id = :id")
    Optional<RoastedCoffeeLot> findByIdForUpdate(@Param("id") UUID id);
}
