package com.flx.porto.roastflow.processing.repository;

import com.flx.porto.roastflow.processing.model.ProcessingBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProcessingBatchRepository
        extends JpaRepository<ProcessingBatch, UUID> {

    boolean existsByBatchCodeIgnoreCase(String batchCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from ProcessingBatch b where b.id = :id")
    Optional<ProcessingBatch> findByIdForUpdate(@Param("id") UUID id);
}
