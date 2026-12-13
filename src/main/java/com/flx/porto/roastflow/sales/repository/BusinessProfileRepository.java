package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.BusinessProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessProfileRepository extends JpaRepository<BusinessProfile, Short> {
}
