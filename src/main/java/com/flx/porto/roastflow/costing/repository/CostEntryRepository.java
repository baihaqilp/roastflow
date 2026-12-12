package com.flx.porto.roastflow.costing.repository;

import com.flx.porto.roastflow.costing.common.CostTargetType;
import com.flx.porto.roastflow.costing.model.CostEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface CostEntryRepository extends JpaRepository<CostEntry, UUID> {

    List<CostEntry> findByTargetTypeAndTargetIdOrderByCreatedAtAscIdAsc(CostTargetType targetType, UUID targetId);

    @Query("select e.targetType as targetType, e.targetId as targetId, sum(e.amount) as total from CostEntry e"
            + " group by e.targetType, e.targetId")
    List<TargetTotal> sumByTarget();

    interface TargetTotal {
        CostTargetType getTargetType();

        UUID getTargetId();

        BigDecimal getTotal();
    }
}
