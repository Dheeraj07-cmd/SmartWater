package com.codecrew.smartwater.alert.service;

//import com.codecrew.smartwater.alert.dto.internal.AlertEmailRequest;
import com.codecrew.smartwater.alert.dto.internal.HouseholdSummaryDto;
import com.codecrew.smartwater.alert.dto.internal.WaterUsageLogDto;
import com.codecrew.smartwater.alert.dto.response.AdminAlertOverviewResponse;
import com.codecrew.smartwater.alert.dto.response.UsageAlertResponse;
import com.codecrew.smartwater.alert.kafka.AlertEventProducer;
import com.codecrew.smartwater.alert.model.UsageAlert;
import com.codecrew.smartwater.alert.repository.UsageAlertRepository;
import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.event.LeakDetectedEvent;
import com.codecrew.smartwater.common.event.MeterReadingCreatedEvent;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AlertEngineService {

    private static final Logger logger = LoggerFactory.getLogger(AlertEngineService.class);

    @Value("${application.alerts.high-usage-threshold-kl:1.500}")
    private BigDecimal highUsageThreshold;

    private final UsageAlertRepository alertRepository;
    private final RestClient restClient;
    private final AlertEventProducer alertEventProducer;

    public AlertEngineService(UsageAlertRepository alertRepository,
                              RestClient.Builder loadBalancedRestClientBuilder,
                              AlertEventProducer alertEventProducer) {
        this.alertRepository = alertRepository;
        this.restClient = loadBalancedRestClientBuilder.build();
        this.alertEventProducer = alertEventProducer;
    }

    /**
     * Runs every night at 2:00 AM or when manually triggered by Admin via billing-service.
     * Intentionally not @Transactional at the outer loop so Hikari DB connections aren't held during HTTP calls.
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void runDailyAnomalyDetection() {
        logger.info("Starting Daily Anomaly & Leak Detection Scan...");

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);

        List<HouseholdSummaryDto> households = fetchAllHouseholds();
        Map<Long, UserDto> residentMap = fetchAllActiveResidents().stream()
                .collect(Collectors.toMap(UserDto::getId, Function.identity(), (a, b) -> a));

        int alertsCreated = 0;

        for (HouseholdSummaryDto household : households) {
            if (household.getMeterId() == null || household.getResidentId() == null) {
                continue;
            }

            UserDto resident = residentMap.get(household.getResidentId());
            if (resident == null) {
                continue;
            }

            // Fetch last 32 days of logs in a single HTTP call
            List<WaterUsageLogDto> recentLogs = fetchUsageLogsByMeter(
                    household.getMeterId(), today.minusDays(32), today);

            if (recentLogs.isEmpty()) {
                continue;
            }

            // 1. Prefer yesterday's log; fall back to latest reading for manual testing
            WaterUsageLogDto targetLog = recentLogs.stream()
                    .filter(log -> yesterday.equals(log.getReadingDate()))
                    .findFirst()
                    .orElse(recentLogs.get(recentLogs.size() - 1));

            LocalDate targetDate = targetLog.getReadingDate();
            BigDecimal dailyConsumption = targetLog.getConsumption();
            if (dailyConsumption == null) {
                continue;
            }

            // 2. Check Static High Usage Threshold (> 1.500 kL)
            if (dailyConsumption.compareTo(highUsageThreshold) > 0) {
                String message = "Your water usage on " + targetDate + " was unusually high ("
                        + dailyConsumption + " kL). Please check your taps.";
                if (createAndNotifyAlert(household.getHouseholdId(), resident, "HIGH_USAGE", message)) {
                    alertsCreated++;
                }
            }

            // 3. Statistical Outlier Detection (Average + 2 * StdDev over preceding 30 days)
            LocalDate windowStart = targetDate.minusDays(30);
            List<WaterUsageLogDto> historicalLogs = recentLogs.stream()
                    .filter(log -> log.getReadingDate() != null
                            && log.getReadingDate().isBefore(targetDate)
                            && !log.getReadingDate().isBefore(windowStart))
                    .collect(Collectors.toList());

            if (historicalLogs.size() >= 7) {
                double average = historicalLogs.stream()
                        .mapToDouble(log -> log.getConsumption().doubleValue())
                        .average()
                        .orElse(0.0);

                double variance = historicalLogs.stream()
                        .mapToDouble(log -> Math.pow(log.getConsumption().doubleValue() - average, 2))
                        .average()
                        .orElse(0.0);

                double stdDev = Math.sqrt(variance);
                double outlierThreshold = average + (2 * stdDev);

                if (dailyConsumption.doubleValue() > outlierThreshold) {
                    String message = "Potential leak detected! Your usage of " + dailyConsumption
                            + " kL on " + targetDate
                            + " is significantly higher than your normal average of "
                            + String.format("%.2f", average) + " kL.";
                    if (createAndNotifyAlert(household.getHouseholdId(), resident, "POTENTIAL_LEAK", message)) {
                        alertsCreated++;
                    }
                }
            }
        }

        logger.info("Daily Anomaly Scan Completed. Households scanned: {}, New alerts generated: {}",
                households.size(), alertsCreated);
    }

    /**
     * Real-time anomaly check triggered immediately by Kafka when a new meter reading is logged.
     */
    public void evaluateSingleReading(MeterReadingCreatedEvent event) {
        if (event == null || event.getMeterId() == null || event.getHouseholdId() == null
                || event.getConsumption() == null || event.getReadingDate() == null) {
            return;
        }

        HouseholdSummaryDto household = fetchHouseholdById(event.getHouseholdId());
        if (household == null || household.getResidentId() == null) {
            logger.debug("Skipping real-time alert check: household {} has no assigned resident.", event.getHouseholdId());
            return;
        }

        UserDto resident = fetchUserById(household.getResidentId());
        if (resident == null) {
            return;
        }

        LocalDate targetDate = event.getReadingDate();
        BigDecimal dailyConsumption = event.getConsumption();

        // 1. Static High Usage Threshold (> 1.500 kL)
        if (dailyConsumption.compareTo(highUsageThreshold) > 0) {
            String message = "Your water usage on " + targetDate + " was unusually high ("
                    + dailyConsumption + " kL). Please check your taps.";
            createAndNotifyAlert(event.getHouseholdId(), resident, "HIGH_USAGE", message);
        }

        // 2. Statistical Outlier Detection (Average + 2 * StdDev over preceding 30 days)
        List<WaterUsageLogDto> historicalLogs = fetchUsageLogsByMeter(
                event.getMeterId(), targetDate.minusDays(30), targetDate.minusDays(1));

        if (historicalLogs.size() >= 7) {
            double average = historicalLogs.stream()
                    .mapToDouble(log -> log.getConsumption().doubleValue())
                    .average()
                    .orElse(0.0);

            double variance = historicalLogs.stream()
                    .mapToDouble(log -> Math.pow(log.getConsumption().doubleValue() - average, 2))
                    .average()
                    .orElse(0.0);

            double stdDev = Math.sqrt(variance);
            double outlierThreshold = average + (2 * stdDev);

            if (dailyConsumption.doubleValue() > outlierThreshold) {
                String message = "Potential leak detected! Your usage of " + dailyConsumption
                        + " kL on " + targetDate
                        + " is significantly higher than your normal average of "
                        + String.format("%.2f", average) + " kL.";
                createAndNotifyAlert(event.getHouseholdId(), resident, "POTENTIAL_LEAK", message);
            }
        }
    }

    private boolean createAndNotifyAlert(Long householdId, UserDto resident, String type, String message) {
        if (alertRepository.existsByHouseholdIdAndAlertTypeAndMessage(householdId, type, message)) {
            return false;
        }

        UsageAlert savedAlert = alertRepository.save(UsageAlert.builder()
                .householdId(householdId)
                .alertType(type)
                .message(message)
                .isRead(false)
                .build());

        alertEventProducer.publishLeakDetected(LeakDetectedEvent.builder()
                .alertId(savedAlert.getId())
                .householdId(householdId)
                .residentId(resident.getId())
                .residentName(resident.getFirstName())
                .residentEmail(resident.getEmail())
                .alertType(type)
                .subject("SmartWater Alert: " + type.replace("_", " "))
                .message(message)
                .build());
        return true;
    }

    // ==================== Resident Alert Methods ====================

    @Transactional(readOnly = true)
    public List<UsageAlertResponse> getResidentAlerts(String email) {
        UserDto user = fetchUserByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User", "email", email);
        }

        HouseholdSummaryDto household = fetchHouseholdByResidentId(user.getId());
        if (household == null) {
            return Collections.emptyList();
        }

        return alertRepository.findByHouseholdIdOrderByCreatedAtDesc(household.getHouseholdId()).stream()
                .map(alert -> UsageAlertResponse.builder()
                        .id(alert.getId())
                        .alertType(alert.getAlertType())
                        .message(alert.getMessage())
                        .isRead(alert.getIsRead())
                        .createdAt(alert.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public void markAlertAsRead(Long alertId, String email) {
        UsageAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("UsageAlert", "id", alertId));

        UserDto user = fetchUserByEmail(email);
        HouseholdSummaryDto household = fetchHouseholdById(alert.getHouseholdId());

        if (user == null || household == null || !user.getId().equals(household.getResidentId())) {
            throw new ApiException("Not authorized to modify this alert", HttpStatus.FORBIDDEN);
        }

        alert.setIsRead(true);
        alertRepository.save(alert);
    }

    // ==================== Internal Admin Overview Methods ====================

    @Transactional(readOnly = true)
    public List<AdminAlertOverviewResponse> getActiveApartmentAlerts(Long apartmentId) {
        List<HouseholdSummaryDto> households = fetchHouseholdsByApartment(apartmentId);
        if (households.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, HouseholdSummaryDto> householdMap = households.stream()
                .collect(Collectors.toMap(HouseholdSummaryDto::getHouseholdId, Function.identity(), (a, b) -> a));

        Map<Long, UserDto> residentMap = fetchAllActiveResidents().stream()
                .collect(Collectors.toMap(UserDto::getId, Function.identity(), (a, b) -> a));

        return alertRepository.findByHouseholdIdInOrderByCreatedAtDesc(householdMap.keySet()).stream()
                .map(alert -> {
                    HouseholdSummaryDto h = householdMap.get(alert.getHouseholdId());
                    UserDto resident = (h != null && h.getResidentId() != null)
                            ? residentMap.get(h.getResidentId())
                            : null;
                    String residentName = resident != null
                            ? (resident.getFirstName() + " " + resident.getLastName()).trim()
                            : "Unassigned";

                    return AdminAlertOverviewResponse.builder()
                            .alertId(alert.getId())
                            .householdId(alert.getHouseholdId())
                            .flatNumber(h != null ? h.getFlatNumber() : "Unknown")
                            .residentName(residentName)
                            .alertType(alert.getAlertType())
                            .message(alert.getMessage())
                            .isReadByResident(alert.getIsRead())
                            .createdAt(alert.getCreatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public long getUnreadAlertCountByApartment(Long apartmentId) {
        List<Long> householdIds = fetchHouseholdsByApartment(apartmentId).stream()
                .map(HouseholdSummaryDto::getHouseholdId)
                .collect(Collectors.toList());

        if (householdIds.isEmpty()) {
            return 0L;
        }
        return alertRepository.countByHouseholdIdInAndIsReadFalse(householdIds);
    }

    @Transactional(readOnly = true)
    public List<UsageAlertResponse> getAlertsByHouseholdId(Long householdId) {
        return alertRepository.findByHouseholdIdOrderByCreatedAtDesc(householdId).stream()
                .map(alert -> UsageAlertResponse.builder()
                        .id(alert.getId())
                        .alertType(alert.getAlertType())
                        .message(alert.getMessage())
                        .isRead(alert.getIsRead())
                        .createdAt(alert.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // ==================== Inter-Service REST Helpers ====================

    private List<HouseholdSummaryDto> fetchAllHouseholds() {
        try {
            ApiResponse<List<HouseholdSummaryDto>> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch households from infrastructure-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<HouseholdSummaryDto> fetchHouseholdsByApartment(Long apartmentId) {
        try {
            ApiResponse<List<HouseholdSummaryDto>> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-apartment/{apartmentId}", apartmentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch households for apartment {}: {}", apartmentId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private HouseholdSummaryDto fetchHouseholdByResidentId(Long residentId) {
        try {
            ApiResponse<HouseholdSummaryDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-resident/{residentId}", residentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.debug("No household found for residentId={}: {}", residentId, ex.getMessage());
            return null;
        }
    }

    private HouseholdSummaryDto fetchHouseholdById(Long householdId) {
        try {
            ApiResponse<HouseholdSummaryDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/{householdId}", householdId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch household {}: {}", householdId, ex.getMessage());
            return null;
        }
    }

    private List<WaterUsageLogDto> fetchUsageLogsByMeter(Long meterId, LocalDate startDate, LocalDate endDate) {
        try {
            ApiResponse<List<WaterUsageLogDto>> response = restClient.get()
                    .uri("http://meter-data-service/api/v1/internal/usage/meter/{meterId}?startDate={s}&endDate={e}",
                            meterId, startDate, endDate)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch usage logs for meter {}: {}", meterId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private UserDto fetchUserByEmail(String email) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/by-email?email={email}", email)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch user {} from user-service: {}", email, ex.getMessage());
            return null;
        }
    }

    private List<UserDto> fetchAllActiveResidents() {
        try {
            ApiResponse<List<UserDto>> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/residents")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch residents from user-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private UserDto fetchUserById(Long userId) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/{id}", userId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch user {} from user-service: {}", userId, ex.getMessage());
            return null;
        }
    }

//    private void sendAlertEmailViaNotificationService(String toEmail, String residentName, String subject, String message) {
//        try {
//            restClient.post()
//                    .uri("http://notification-service/api/v1/internal/notifications/alert-email")
//                    .body(AlertEmailRequest.builder()
//                            .toEmail(toEmail)
//                            .residentName(residentName)
//                            .subject(subject)
//                            .messageContent(message)
//                            .build())
//                    .retrieve()
//                    .toBodilessEntity();
//        } catch (Exception ex) {
//            logger.debug("notification-service not available yet; skipped email for {}: {}", toEmail, ex.getMessage());
//        }
//    }
}