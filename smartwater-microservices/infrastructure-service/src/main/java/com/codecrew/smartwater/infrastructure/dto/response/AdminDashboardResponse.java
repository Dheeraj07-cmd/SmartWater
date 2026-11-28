package com.codecrew.smartwater.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardResponse {
    private long totalHouseholds;
    private BigDecimal totalConsumptionKl;
    private long activeAlerts;
    private long pendingInvoices;
    private List<HouseholdComparisonDto> householdComparisons;

    private BigDecimal totalSharedExpenses;
    private BigDecimal totalAllocatedExpenses;
    private BigDecimal totalMeteredRevenue;

    private List<MeterHealthDto> meterHealth;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HouseholdComparisonDto {
        private String flatNumber;
        private BigDecimal usage;
        private BigDecimal average;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MeterHealthDto {
        private Long meterId;
        private String flatNumber;
        private String meterNumber;
        private String status; // ACTIVE, INACTIVE, FAULTY, or UNASSIGNED
        private BigDecimal lastReadingValue;
        private LocalDate lastReadingDate;
    }
}