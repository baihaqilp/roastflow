package com.flx.porto.roastflow.sales.repository;

import com.flx.porto.roastflow.sales.common.PaymentMethod;
import com.flx.porto.roastflow.sales.model.Sale;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaleRepository extends JpaRepository<Sale, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    // Serializes two cancellations of the same sale, so its stock is never returned twice.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") UUID id);

    Page<Sale> findBySaleDate(LocalDate saleDate, Pageable pageable);

    // Only money actually received counts: paid and completed sales.
    @Query("select s.saleDate as saleDate, s.paymentMethod as paymentMethod, count(s) as saleCount, sum(s.total) as total from Sale s"
            + " where s.saleDate between :from and :to and s.status in (com.flx.porto.roastflow.sales.common.SaleStatus.PAID,"
            + " com.flx.porto.roastflow.sales.common.SaleStatus.COMPLETED)"
            + " group by s.saleDate, s.paymentMethod order by s.saleDate")
    List<DailyTotal> sumPaidByDayAndMethod(@Param("from") LocalDate from, @Param("to") LocalDate to);

    interface DailyTotal {
        LocalDate getSaleDate();

        PaymentMethod getPaymentMethod();

        Long getSaleCount();

        BigDecimal getTotal();
    }
}
