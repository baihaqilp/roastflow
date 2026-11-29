package com.flx.porto.roastflow.roasting.repository;

import com.flx.porto.roastflow.roasting.model.RoastingBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RoastingBatchRepository extends JpaRepository<RoastingBatch, UUID> {

    boolean existsByBatchCodeIgnoreCase(String batchCode);

    List<RoastingBatch> findByGreenBeanLotIdInOrderByRoastDateAscCreatedAtAscIdAsc(Collection<UUID> greenBeanLotIds);
}
