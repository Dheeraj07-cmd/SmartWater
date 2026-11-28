package com.codecrew.smartwater.meterdata.service;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.enums.ReadingSource;
import com.codecrew.smartwater.common.event.MeterReadingCreatedEvent;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.meterdata.dto.internal.HouseholdSummaryDto;
import com.codecrew.smartwater.meterdata.dto.internal.UpdateLastReadingRequest;
import com.codecrew.smartwater.meterdata.dto.internal.WaterMeterDto;
import com.codecrew.smartwater.meterdata.dto.request.MeterReadingRequest;
import com.codecrew.smartwater.meterdata.dto.response.WaterUsageLogResponse;
import com.codecrew.smartwater.meterdata.kafka.MeterEventProducer;
import com.codecrew.smartwater.meterdata.model.WaterUsageLog;
import com.codecrew.smartwater.meterdata.repository.WaterUsageLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WaterUsageService {

    private static final Logger logger = LoggerFactory.getLogger(WaterUsageService.class);

    private final WaterUsageLogRepository logRepository;
    private final RestClient restClient;
    private final MeterEventProducer meterEventProducer;

    public WaterUsageService(WaterUsageLogRepository logRepository,
                             RestClient.Builder loadBalancedRestClientBuilder,
                             MeterEventProducer meterEventProducer) {
        this.logRepository = logRepository;
        this.restClient = loadBalancedRestClientBuilder.build();
        this.meterEventProducer = meterEventProducer;
    }

    @CacheEvict(value = "residentUsage", allEntries = true)
    @Transactional
    public WaterUsageLogResponse recordManualReading(MeterReadingRequest request) {
        String meterNumber = request.getMeterNumber().trim();
        WaterMeterDto meter = fetchMeterByNumber(meterNumber);
        if (meter == null) {
            throw new ResourceNotFoundException("WaterMeter", "meterNumber", meterNumber);
        }

        WaterUsageLog saved = processAndSaveReading(
                meter, request.getReadingDate(), request.getConsumption(), ReadingSource.MANUAL, false, true);
        return toResponse(saved, meter.getMeterNumber());
    }

    @CacheEvict(value = "residentUsage", allEntries = true)
    @Transactional
    public String processCsvUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("CSV file is empty", HttpStatus.BAD_REQUEST);
        }

        int successCount = 0;
        int errorCount = 0;
        Map<String, WaterMeterDto> meterCache = new HashMap<>();
        Set<Long> updatedMeterIds = new HashSet<>();

        try (BufferedReader br = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
            String line;
            boolean isHeader = true;

            while ((line = br.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                if (isHeader) {
                    isHeader = false;
                    continue;
                }

                String[] data = line.split(",");
                if (data.length < 3) {
                    errorCount++;
                    continue;
                }

                try {
                    String meterNumber = data[0].trim();
                    LocalDate date = LocalDate.parse(data[1].trim());
                    BigDecimal consumption = new BigDecimal(data[2].trim());

                    if (consumption.compareTo(BigDecimal.ZERO) <= 0) {
                        errorCount++;
                        continue;
                    }

                    WaterMeterDto meter = meterCache.computeIfAbsent(meterNumber, this::fetchMeterByNumber);
                    if (meter != null && !logRepository.existsByMeterIdAndReadingDate(meter.getId(), date)) {
                        processAndSaveReading(meter, date, consumption, ReadingSource.CSV_UPLOAD, false, false);
                        updatedMeterIds.add(meter.getId());
                        successCount++;
                    } else {
                        errorCount++;
                    }
                } catch (Exception e) {
                    errorCount++;
                }
            }
        } catch (Exception e) {
            throw new ApiException("Failed to parse CSV file: " + e.getMessage(), HttpStatus.BAD_REQUEST);
        }

        // Sync final cumulative reading per touched meter to infrastructure-service
        for (WaterMeterDto meter : meterCache.values()) {
            if (meter != null && updatedMeterIds.contains(meter.getId()) && meter.getLastReadingDate() != null) {
                syncMeterLastReading(meter.getId(), meter.getLastReadingValue(), meter.getLastReadingDate());
            }
        }

        return String.format("CSV Upload complete. Successfully imported: %d, Failed/Skipped: %d", successCount, errorCount);
    }

    @CacheEvict(value = "residentUsage", allEntries = true)
    @Transactional
    public WaterUsageLog processAndSaveReading(WaterMeterDto meter, LocalDate date,
                                               BigDecimal consumption, ReadingSource source,
                                               boolean isSimulated, boolean syncImmediately) {

        if (logRepository.existsByMeterIdAndReadingDate(meter.getId(), date)) {
            throw new ApiException("Reading already exists for this meter on " + date, HttpStatus.CONFLICT);
        }

        BigDecimal previousReading = meter.getLastReadingValue() != null ? meter.getLastReadingValue() : BigDecimal.ZERO;
        BigDecimal newCumulativeReading = previousReading.add(consumption);

        WaterUsageLog log = WaterUsageLog.builder()
                .meterId(meter.getId())
                .readingDate(date)
                .consumption(consumption)
                .currentReading(newCumulativeReading)
                .readingSource(source)
                .isSimulated(isSimulated)
                .build();

        WaterUsageLog savedLog = logRepository.save(log);

        // Update in-memory meter snapshot so batched loops maintain accurate cumulative totals
        if (meter.getLastReadingDate() == null || !date.isBefore(meter.getLastReadingDate())) {
            meter.setLastReadingValue(newCumulativeReading);
            meter.setLastReadingDate(date);
            if (syncImmediately) {
                syncMeterLastReading(meter.getId(), newCumulativeReading, date);
            }
        }

        meterEventProducer.publishMeterReadingCreated(MeterReadingCreatedEvent.builder()
                .logId(savedLog.getId())
                .meterId(meter.getId())
                .meterNumber(meter.getMeterNumber())
                .householdId(meter.getHouseholdId())
                .apartmentId(meter.getApartmentId())
                .readingDate(savedLog.getReadingDate())
                .currentReading(savedLog.getCurrentReading())
                .consumption(savedLog.getConsumption())
                .readingSource(savedLog.getReadingSource().name())
                .isSimulated(savedLog.getIsSimulated())
                .build());

        return savedLog;
    }

    @Cacheable(value = "residentUsage",
            key = "#email + ':' + (#startDate != null ? #startDate : 'default') + ':' + (#endDate != null ? #endDate : 'default')",
            unless = "#result == null || #result.isEmpty()")
    @Transactional(readOnly = true)
    public List<WaterUsageLogResponse> getResidentUsageHistory(String email, LocalDate startDate, LocalDate endDate) {
        logger.info("Cache MISS — querying usage history for {}", email);

        UserDto user = fetchUserByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User", "email", email);
        }

        HouseholdSummaryDto household = fetchHouseholdByResidentId(user.getId());
        if (household == null || household.getMeterId() == null) {
            return Collections.emptyList();
        }

        LocalDate resolvedEnd = endDate != null ? endDate : LocalDate.now();
        LocalDate resolvedStart = startDate != null ? startDate : resolvedEnd.minusDays(30);

        return logRepository
                .findByMeterIdAndReadingDateBetweenOrderByReadingDateAsc(household.getMeterId(), resolvedStart, resolvedEnd)
                .stream()
                .map(log -> toResponse(log, household.getMeterNumber()))
                .collect(Collectors.toList());
    }

    // ==================== Internal Aggregation & Query Methods ====================

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> getTotalsByMeterForApartment(Long apartmentId, LocalDate startDate, LocalDate endDate) {
        List<HouseholdSummaryDto> households = fetchHouseholdsByApartment(apartmentId);
        List<Long> meterIds = households.stream()
                .map(HouseholdSummaryDto::getMeterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        if (meterIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, BigDecimal> totals = new HashMap<>();
        for (Object[] row : logRepository.sumConsumptionGroupedByMeterIds(meterIds, startDate, endDate)) {
            Long meterId = ((Number) row[0]).longValue();
            BigDecimal sum = row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
            totals.put(meterId, sum);
        }
        return totals;
    }

    @Transactional(readOnly = true)
    public List<WaterUsageLogResponse> getUsageLogsByMeter(Long meterId, LocalDate startDate, LocalDate endDate) {
        return logRepository
                .findByMeterIdAndReadingDateBetweenOrderByReadingDateAsc(meterId, startDate, endDate)
                .stream()
                .map(log -> toResponse(log, null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public BigDecimal getTotalConsumptionByMeter(Long meterId, LocalDate startDate, LocalDate endDate) {
        BigDecimal sum = logRepository.sumConsumptionByMeterIdAndDateRange(meterId, startDate, endDate);
        return sum != null ? sum : BigDecimal.ZERO;
    }

    // ==================== Inter-Service REST Helpers ====================

    public WaterMeterDto fetchMeterById(Long meterId) {
        try {
            ApiResponse<WaterMeterDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/meters/{meterId}", meterId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch meter {} from infrastructure-service: {}", meterId, ex.getMessage());
            return null;
        }
    }

    public WaterMeterDto fetchMeterByNumber(String meterNumber) {
        try {
            ApiResponse<WaterMeterDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/meters/by-number/{meterNumber}", meterNumber)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch meter '{}' from infrastructure-service: {}", meterNumber, ex.getMessage());
            return null;
        }
    }

    public List<WaterMeterDto> fetchActiveVirtualMeters() {
        try {
            ApiResponse<List<WaterMeterDto>> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/meters/active-virtual")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch active virtual meters from infrastructure-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    public void syncMeterLastReading(Long meterId, BigDecimal lastReadingValue, LocalDate lastReadingDate) {
        try {
            restClient.patch()
                    .uri("http://infrastructure-service/api/v1/internal/meters/{meterId}/last-reading", meterId)
                    .body(new UpdateLastReadingRequest(lastReadingValue, lastReadingDate))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            logger.warn("Failed to sync last reading for meter {}: {}", meterId, ex.getMessage());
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

    private WaterUsageLogResponse toResponse(WaterUsageLog log, String meterNumber) {
        return WaterUsageLogResponse.builder()
                .id(log.getId())
                .meterId(log.getMeterId())
                .meterNumber(meterNumber)
                .readingDate(log.getReadingDate())
                .currentReading(log.getCurrentReading())
                .consumption(log.getConsumption())
                .readingSource(log.getReadingSource())
                .isSimulated(log.getIsSimulated())
                .build();
    }
}