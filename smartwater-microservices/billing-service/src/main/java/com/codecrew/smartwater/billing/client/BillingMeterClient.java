package com.codecrew.smartwater.billing.client;

import com.codecrew.smartwater.billing.repository.BillingUsageLedgerRepository;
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
import java.util.HashMap;
import java.util.Map;

@Component
public class BillingMeterClient {

    private static final Logger logger = LoggerFactory.getLogger(BillingMeterClient.class);

    private final RestClient restClient;
    private final BillingUsageLedgerRepository usageLedgerRepo;

    public BillingMeterClient(RestClient.Builder loadBalancedRestClientBuilder,
                              BillingUsageLedgerRepository usageLedgerRepo) {
        this.restClient = loadBalancedRestClientBuilder.build();
        this.usageLedgerRepo = usageLedgerRepo;
    }

    @Retry(name = "meterDataService")
    @CircuitBreaker(name = "meterDataService", fallbackMethod = "meterUsageCqrsFallback")
    public Map<Long, BigDecimal> fetchMeterUsageTotals(Long apartmentId, LocalDate startDate, LocalDate endDate) {
        ApiResponse<Map<Long, BigDecimal>> response = restClient.get()
                .uri("http://meter-data-service/api/v1/internal/usage/totals-by-meter?apartmentId={apt}&startDate={s}&endDate={e}",
                        apartmentId, startDate, endDate)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        if (response != null && response.getData() != null && !response.getData().isEmpty()) {
            return response.getData();
        }
        return loadFromLocalCqrsLedger(apartmentId, startDate, endDate);
    }

    public Map<Long, BigDecimal> meterUsageCqrsFallback(Long apartmentId, LocalDate startDate, LocalDate endDate, Throwable ex) {
        logger.warn("CircuitBreaker fallback [meterDataService] — serving apartmentId={} from CQRS billing_usage_ledger: {}",
                apartmentId, ex.getMessage());
        return loadFromLocalCqrsLedger(apartmentId, startDate, endDate);
    }

    private Map<Long, BigDecimal> loadFromLocalCqrsLedger(Long apartmentId, LocalDate startDate, LocalDate endDate) {
        Map<Long, BigDecimal> localTotals = new HashMap<>();
        for (Object[] row : usageLedgerRepo.sumConsumptionByApartmentAndDateRange(apartmentId, startDate, endDate)) {
            Long meterId = ((Number) row[0]).longValue();
            BigDecimal sum = row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
            localTotals.put(meterId, sum);
        }
        return localTotals;
    }
}