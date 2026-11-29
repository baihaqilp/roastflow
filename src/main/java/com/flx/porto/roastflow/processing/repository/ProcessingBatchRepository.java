package com.flx.porto.roastflow.processing.repository;

import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProcessingBatchRepository
        extends JpaRepository<ProcessingBatch, UUID> {

    boolean existsByBatchCodeIgnoreCase(String batchCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    // Fail after 3 s instead of waiting indefinitely; surfaced as 409 so the client can retry.
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select b from ProcessingBatch b where b.id = :id")
    Optional<ProcessingBatch> findByIdForUpdate(@Param("id") UUID id);

    List<ProcessingBatch> findByCherryLotIdInOrderByStartDateAscCreatedAtAscIdAsc(Collection<UUID> cherryLotIds);
}
