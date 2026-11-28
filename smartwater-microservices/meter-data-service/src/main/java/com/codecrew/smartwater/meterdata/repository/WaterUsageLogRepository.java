package com.codecrew.smartwater.meterdata.repository;

import com.codecrew.smartwater.meterdata.model.WaterUsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface WaterUsageLogRepository extends JpaRepository<WaterUsageLog, Long> {

    boolean existsByMeterIdAndReadingDate(Long meterId, LocalDate readingDate);

    List<WaterUsageLog> findByMeterIdAndReadingDateBetweenOrderByReadingDateAsc(
            Long meterId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT COALESCE(SUM(w.consumption), 0) FROM WaterUsageLog w " +
            "WHERE w.meterId = :meterId AND w.readingDate BETWEEN :startDate AND :endDate")
    BigDecimal sumConsumptionByMeterIdAndDateRange(
            @Param("meterId") Long meterId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT w.meterId, SUM(w.consumption) FROM WaterUsageLog w " +
            "WHERE w.meterId IN :meterIds AND w.readingDate BETWEEN :startDate AND :endDate " +
            "GROUP BY w.meterId")
    List<Object[]> sumConsumptionGroupedByMeterIds(
            @Param("meterIds") Collection<Long> meterIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}