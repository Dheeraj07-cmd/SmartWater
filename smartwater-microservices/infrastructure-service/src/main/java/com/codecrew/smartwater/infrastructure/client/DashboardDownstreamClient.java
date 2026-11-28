package com.codecrew.smartwater.infrastructure.client;

import com.codecrew.smartwater.common.ApiResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;

@Component
public class DashboardDownstreamClient {

    private static final Logger logger = LoggerFactory.getLogger(DashboardDownstreamClient.class);

    private final RestClient restClient;

    public DashboardDownstreamClient(RestClient.Builder loadBalancedRestClientBuilder) {
        this.restClient = loadBalancedRestClientBuilder.build();
    }

    @Retry(name = "meterDataService")
    @CircuitBreaker(name = "meterDataService", fallbackMethod = "meterUsageFallback")
    public Map<Long, BigDecimal> fetchMeterUsageTotals(Long apartmentId, LocalDate start, LocalDate end) {
        ApiResponse<Map<Long, BigDecimal>> response = restClient.get()
                .uri("http://meter-data-service/api/v1/internal/usage/totals-by-meter?apartmentId={apt}&startDate={s}&endDate={e}",
                        apartmentId, start, end)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (response != null && response.getData() != null) ? response.getData() : Collections.emptyMap();
    }

    public Map<Long, BigDecimal> meterUsageFallback(Long apartmentId, LocalDate start, LocalDate end, Throwable ex) {
        logger.warn("CircuitBreaker fallback [meterDataService] for apartmentId={}: {}", apartmentId, ex.getMessage());
        return Collections.emptyMap();
    }

    @Retry(name = "alertService")
    @CircuitBreaker(name = "alertService", fallbackMethod = "unreadAlertCountFallback")
    public long fetchUnreadAlertCount(Long apartmentId) {
        ApiResponse<Long> response = restClient.get()
                .uri("http://alert-service/api/v1/internal/alerts/apartment/{apartmentId}/unread-count", apartmentId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (response != null && response.getData() != null) ? response.getData() : 0L;
    }

    public long unreadAlertCountFallback(Long apartmentId, Throwable ex) {
        logger.warn("CircuitBreaker fallback [alertService] for apartmentId={}: {}", apartmentId, ex.getMessage());
        return 0L;
    }

    @Retry(name = "billingService")
    @CircuitBreaker(name = "billingService", fallbackMethod = "billingSummaryFallback")
    public Map<String, Object> fetchBillingSummary(Long apartmentId) {
        ApiResponse<Map<String, Object>> response = restClient.get()
                .uri("http://billing-service/api/v1/internal/billing/apartment/{apartmentId}/summary", apartmentId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (response != null && response.getData() != null) ? response.getData() : Collections.emptyMap();
    }

    public Map<String, Object> billingSummaryFallback(Long apartmentId, Throwable ex) {
        logger.warn("CircuitBreaker fallback [billingService] for apartmentId={}: {}", apartmentId, ex.getMessage());
        return Collections.emptyMap();
    }

    @Retry(name = "billingService")
    @CircuitBreaker(name = "billingService", fallbackMethod = "activeTariffFallback")
    public Map<String, Object> fetchActiveTariff(Long apartmentId) {
        ApiResponse<Map<String, Object>> response = restClient.get()
                .uri("http://billing-service/api/v1/internal/billing/apartment/{apartmentId}/active-tariff", apartmentId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return (response != null && response.getData() != null) ? response.getData() : Collections.emptyMap();
    }

    public Map<String, Object> activeTariffFallback(Long apartmentId, Throwable ex) {
        logger.warn("CircuitBreaker fallback [billingService/activeTariff] for apartmentId={}: {}", apartmentId, ex.getMessage());
        return Collections.emptyMap();
    }
}