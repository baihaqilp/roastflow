package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanDisposition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface GreenBeanDispositionRepository extends JpaRepository<GreenBeanDisposition, UUID> {

    List<GreenBeanDisposition> findByLotIdInOrderByDispositionDateAscCreatedAtAscIdAsc(Collection<UUID> lotIds);

    List<GreenBeanDisposition> findByLotIdOrderByDispositionDateAscCreatedAtAscIdAsc(UUID lotId);
}
