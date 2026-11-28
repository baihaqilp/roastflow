package com.flx.porto.roastflow.greenbean.repository;

import com.flx.porto.roastflow.greenbean.model.GreenBeanDisposition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface GreenBeanDispositionRepository extends JpaRepository<GreenBeanDisposition, UUID> {
}
