package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.model.SaleLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Lines with their sale and allocations in one query each, for costing reports.
public interface SaleLineRepository extends JpaRepository<SaleLine, UUID> {

    @Query("select distinct l from SaleLine l join fetch l.sale s left join fetch l.allocations where s.id = :saleId")
    List<SaleLine> findWithAllocationsBySaleId(@Param("saleId") UUID saleId);

    @Query("select distinct l from SaleLine l join fetch l.sale s left join fetch l.allocations"
            + " where s.status <> com.flx.porto.roastflow.sales.common.SaleStatus.CANCELED and s.saleDate between :from and :to")
    List<SaleLine> findKeptWithAllocationsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select distinct l from SaleLine l join fetch l.sale s left join fetch l.allocations"
            + " where s.status <> com.flx.porto.roastflow.sales.common.SaleStatus.CANCELED")
    List<SaleLine> findAllKeptWithAllocations();
}
