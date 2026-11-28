package com.codecrew.smartwater.billing.repository;

import com.codecrew.smartwater.billing.model.BillingUsageLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface BillingUsageLedgerRepository extends JpaRepository<BillingUsageLedger, Long> {

    boolean existsByMeterIdAndReadingDate(Long meterId, LocalDate readingDate);

    @Query("SELECT l.meterId, SUM(l.consumptionKl) FROM BillingUsageLedger l " +
            "WHERE l.apartmentId = :apartmentId AND l.readingDate BETWEEN :startDate AND :endDate " +
            "GROUP BY l.meterId")
    List<Object[]> sumConsumptionByApartmentAndDateRange(
            @Param("apartmentId") Long apartmentId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}