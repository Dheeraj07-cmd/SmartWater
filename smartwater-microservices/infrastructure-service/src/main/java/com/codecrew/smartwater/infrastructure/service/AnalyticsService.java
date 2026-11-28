package com.codecrew.smartwater.infrastructure.service;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.infrastructure.client.DashboardDownstreamClient;
import com.codecrew.smartwater.infrastructure.dto.request.TariffPlanRequest;
import com.codecrew.smartwater.infrastructure.dto.response.AdminAlertOverviewResponse;
import com.codecrew.smartwater.infrastructure.dto.response.AdminDashboardResponse;
import com.codecrew.smartwater.infrastructure.dto.response.TariffSimulationResponse;
import com.codecrew.smartwater.infrastructure.model.Household;
import com.codecrew.smartwater.infrastructure.model.WaterMeter;
import com.codecrew.smartwater.infrastructure.repository.HouseholdRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final Logger logger = LoggerFactory.getLogger(AnalyticsService.class);

    private final HouseholdRepository householdRepository;
    private final RestClient restClient;
    private final DashboardDownstreamClient downstreamClient;

    public AnalyticsService(HouseholdRepository householdRepository,
                            RestClient.Builder loadBalancedRestClientBuilder,
                            DashboardDownstreamClient downstreamClient) {
        this.householdRepository = householdRepository;
        this.restClient = loadBalancedRestClientBuilder.build();
        this.downstreamClient = downstreamClient;
    }

    @Cacheable(value = "dashboardStats", key = "#apartmentId")
    @Transactional(readOnly = true)
    public AdminDashboardResponse getAdminDashboardAnalytics(Long apartmentId) {
        logger.info("Cache MISS — computing live dashboard analytics for apartmentId={}", apartmentId);

        List<Household> households = householdRepository.findByApartmentId(apartmentId);
        long totalHouseholds = households.size();

        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(30);

        Map<Long, BigDecimal> meterUsageMap = downstreamClient.fetchMeterUsageTotals(apartmentId, startDate, today);

        BigDecimal totalConsumptionKl = meterUsageMap.values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal avgUsage = totalHouseholds > 0
                ? totalConsumptionKl.divide(BigDecimal.valueOf(totalHouseholds), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<AdminDashboardResponse.HouseholdComparisonDto> comparisons = households.stream()
                .map(h -> {
                    BigDecimal usage = (h.getWaterMeter() != null)
                            ? meterUsageMap.getOrDefault(h.getWaterMeter().getId(), BigDecimal.ZERO)
                            : BigDecimal.ZERO;
                    return AdminDashboardResponse.HouseholdComparisonDto.builder()
                            .flatNumber(h.getFlatNumber())
                            .usage(usage)
                            .average(avgUsage)
                            .build();
                })
                .collect(Collectors.toList());

        List<AdminDashboardResponse.MeterHealthDto> meterHealthList = households.stream()
                .map(h -> {
                    WaterMeter m = h.getWaterMeter();
                    if (m == null) {
                        return AdminDashboardResponse.MeterHealthDto.builder()
                                .meterId(null)
                                .flatNumber(h.getFlatNumber())
                                .meterNumber("No Meter")
                                .status("UNASSIGNED")
                                .lastReadingValue(BigDecimal.ZERO)
                                .lastReadingDate(null)
                                .build();
                    }
                    return AdminDashboardResponse.MeterHealthDto.builder()
                            .meterId(m.getId())
                            .flatNumber(h.getFlatNumber())
                            .meterNumber(m.getMeterNumber())
                            .status(m.getStatus().name())
                            .lastReadingValue(m.getLastReadingValue() != null ? m.getLastReadingValue() : BigDecimal.ZERO)
                            .lastReadingDate(m.getLastReadingDate())
                            .build();
                })
                .collect(Collectors.toList());

        long activeAlerts = downstreamClient.fetchUnreadAlertCount(apartmentId);
        Map<String, Object> billingSummary = downstreamClient.fetchBillingSummary(apartmentId);

        long pendingInvoices = billingSummary.get("pendingInvoices") instanceof Number n ? n.longValue() : 0L;
        BigDecimal totalSharedExpenses = toBigDecimal(billingSummary.get("totalSharedExpenses"));
        BigDecimal totalAllocatedExpenses = toBigDecimal(billingSummary.get("totalAllocatedExpenses"));
        BigDecimal totalMeteredRevenue = toBigDecimal(billingSummary.get("totalMeteredRevenue"));

        return AdminDashboardResponse.builder()
                .totalHouseholds(totalHouseholds)
                .totalConsumptionKl(totalConsumptionKl)
                .activeAlerts(activeAlerts)
                .pendingInvoices(pendingInvoices)
                .householdComparisons(comparisons)
                .totalSharedExpenses(totalSharedExpenses)
                .totalAllocatedExpenses(totalAllocatedExpenses)
                .totalMeteredRevenue(totalMeteredRevenue)
                .meterHealth(meterHealthList)
                .build();
    }

    @Transactional(readOnly = true)
    public List<AdminAlertOverviewResponse> getActiveApartmentAlerts(Long apartmentId) {
        try {
            ApiResponse<List<AdminAlertOverviewResponse>> response = restClient.get()
                    .uri("http://alert-service/api/v1/internal/alerts/apartment/{apartmentId}", apartmentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.debug("alert-service unavailable for apartmentId={}: {}", apartmentId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    @Transactional(readOnly = true)
    public TariffSimulationResponse simulateTariffChanges(Long apartmentId, TariffPlanRequest hypothetical) {
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        LocalDate start = lastMonth.atDay(1);
        LocalDate end = lastMonth.atEndOfMonth();

        List<Household> households = householdRepository.findByApartmentId(apartmentId);
        Map<Long, BigDecimal> usageByMeter = downstreamClient.fetchMeterUsageTotals(apartmentId, start, end);
        Map<String, Object> activeTariff = downstreamClient.fetchActiveTariff(apartmentId);

        BigDecimal totalKl = BigDecimal.ZERO;
        BigDecimal currentRevenue = BigDecimal.ZERO;
        BigDecimal simulatedRevenue = BigDecimal.ZERO;

        for (Household h : households) {
            BigDecimal usageKl = (h.getWaterMeter() != null)
                    ? usageByMeter.getOrDefault(h.getWaterMeter().getId(), BigDecimal.ZERO)
                    : BigDecimal.ZERO;
            totalKl = totalKl.add(usageKl);

            simulatedRevenue = simulatedRevenue.add(calculateTieredCharge(
                    usageKl,
                    hypothetical.getBaseRatePerKl(),
                    hypothetical.getTier1ThresholdKl(),
                    hypothetical.getTier2RatePerKl(),
                    hypothetical.getTier2ThresholdKl(),
                    hypothetical.getTier3RatePerKl()
            ));

            if (!activeTariff.isEmpty()) {
                currentRevenue = currentRevenue.add(calculateTieredCharge(
                        usageKl,
                        toBigDecimal(activeTariff.get("baseRatePerKl")),
                        toBigDecimal(activeTariff.get("tier1ThresholdKl")),
                        toBigDecimal(activeTariff.get("tier2RatePerKl")),
                        toBigDecimalOrNull(activeTariff.get("tier2ThresholdKl")),
                        toBigDecimalOrNull(activeTariff.get("tier3RatePerKl"))
                ));
            }
        }

        BigDecimal diff = simulatedRevenue.subtract(currentRevenue);
        BigDecimal pctChange = currentRevenue.compareTo(BigDecimal.ZERO) > 0
                ? diff.multiply(BigDecimal.valueOf(100)).divide(currentRevenue, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return TariffSimulationResponse.builder()
                .referencePeriod(lastMonth.toString())
                .totalConsumptionKl(totalKl.setScale(2, RoundingMode.HALF_UP))
                .currentProjectedRevenue(currentRevenue.setScale(2, RoundingMode.HALF_UP))
                .simulatedProjectedRevenue(simulatedRevenue.setScale(2, RoundingMode.HALF_UP))
                .revenueDifference(diff.setScale(2, RoundingMode.HALF_UP))
                .percentageChange(pctChange)
                .build();
    }

    private BigDecimal calculateTieredCharge(BigDecimal usageKl,
                                             BigDecimal baseRate,
                                             BigDecimal tier1Threshold,
                                             BigDecimal tier2Rate,
                                             BigDecimal tier2Threshold,
                                             BigDecimal tier3Rate) {
        if (usageKl == null || usageKl.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (usageKl.compareTo(tier1Threshold) <= 0) {
            return usageKl.multiply(baseRate);
        }

        BigDecimal tier1Cost = tier1Threshold.multiply(baseRate);
        BigDecimal remaining = usageKl.subtract(tier1Threshold);

        if (tier2Threshold != null && tier3Rate != null && usageKl.compareTo(tier2Threshold) > 0) {
            BigDecimal tier2Span = tier2Threshold.subtract(tier1Threshold).max(BigDecimal.ZERO);
            BigDecimal tier3Span = usageKl.subtract(tier2Threshold);
            return tier1Cost.add(tier2Span.multiply(tier2Rate)).add(tier3Span.multiply(tier3Rate));
        }

        return tier1Cost.add(remaining.multiply(tier2Rate));
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        return new BigDecimal(val.toString());
    }

    private BigDecimal toBigDecimalOrNull(Object val) {
        if (val == null) return null;
        return new BigDecimal(val.toString());
    }
}