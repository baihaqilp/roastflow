package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanSorting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

public interface GreenBeanSortingRepository extends JpaRepository<GreenBeanSorting, UUID> {

    List<GreenBeanSorting> findBySourceLotIdOrderBySortedDateAscCreatedAtAsc(UUID sourceLotId);

    List<GreenBeanSorting> findBySourceLotIdInOrderBySortedDateAscCreatedAtAscIdAsc(Collection<UUID> sourceLotIds);
}
