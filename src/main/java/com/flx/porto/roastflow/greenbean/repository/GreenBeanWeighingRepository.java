package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanWeighing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GreenBeanWeighingRepository extends JpaRepository<GreenBeanWeighing, UUID> {

    List<GreenBeanWeighing> findByLotIdOrderByWeighedDateAscCreatedAtAsc(UUID lotId);
}
