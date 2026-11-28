package com.flx.porto.roastflow.roasting.repository;

import com.flx.porto.roastflow.roasting.model.RoastedCoffeeWeighing;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RoastedCoffeeWeighingRepository extends JpaRepository<RoastedCoffeeWeighing, UUID> {

    List<RoastedCoffeeWeighing> findByLotIdOrderByWeighedDateAscCreatedAtAsc(UUID lotId);
}
