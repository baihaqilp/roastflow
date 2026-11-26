package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanLot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GreenBeanLotRepository
        extends JpaRepository<GreenBeanLot, UUID> {

    boolean existsByLotCodeIgnoreCase(String lotCode);

    boolean existsByProcessingBatchId(UUID processingBatchId);
}
