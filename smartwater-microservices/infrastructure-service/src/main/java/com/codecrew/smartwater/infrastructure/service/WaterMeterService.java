package com.codecrew.smartwater.infrastructure.service;

import com.codecrew.smartwater.common.enums.MeterStatus;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.infrastructure.dto.request.UpdateLastReadingRequest;
import com.codecrew.smartwater.infrastructure.dto.request.WaterMeterRequest;
import com.codecrew.smartwater.infrastructure.dto.response.WaterMeterResponse;
import com.codecrew.smartwater.infrastructure.model.Household;
import com.codecrew.smartwater.infrastructure.model.WaterMeter;
import com.codecrew.smartwater.infrastructure.repository.HouseholdRepository;
import com.codecrew.smartwater.infrastructure.repository.WaterMeterRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class WaterMeterService {

    private final WaterMeterRepository waterMeterRepository;
    private final HouseholdRepository householdRepository;

    public WaterMeterService(WaterMeterRepository waterMeterRepository, HouseholdRepository householdRepository) {
        this.waterMeterRepository = waterMeterRepository;
        this.householdRepository = householdRepository;
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public WaterMeterResponse createWaterMeter(WaterMeterRequest request) {
        if (waterMeterRepository.existsByMeterNumber(request.getMeterNumber())) {
            throw new ApiException("Meter number already in use", HttpStatus.BAD_REQUEST);
        }

        Household household = householdRepository.findById(request.getHouseholdId())
                .orElseThrow(() -> new ResourceNotFoundException("Household", "id", request.getHouseholdId()));

        if (household.getWaterMeter() != null) {
            throw new ApiException("Household already has an active water meter", HttpStatus.BAD_REQUEST);
        }

        WaterMeter meter = WaterMeter.builder()
                .meterNumber(request.getMeterNumber())
                .installationDate(request.getInstallationDate())
                .isVirtual(request.getIsVirtual())
                .status(MeterStatus.ACTIVE)
                .lastReadingValue(BigDecimal.ZERO)
                .household(household)
                .build();

        return mapToResponse(waterMeterRepository.save(meter));
    }

    @Transactional(readOnly = true)
    public WaterMeterResponse getMeterById(Long id) {
        WaterMeter meter = waterMeterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("WaterMeter", "id", id));
        return mapToResponse(meter);
    }

    @Transactional(readOnly = true)
    public WaterMeterResponse getMeterByNumber(String meterNumber) {
        WaterMeter meter = waterMeterRepository.findByMeterNumber(meterNumber)
                .orElseThrow(() -> new ResourceNotFoundException("WaterMeter", "meterNumber", meterNumber));
        return mapToResponse(meter);
    }

    @Transactional(readOnly = true)
    public List<WaterMeterResponse> getActiveVirtualMeters() {
        return waterMeterRepository.findAllByStatusAndIsVirtual(MeterStatus.ACTIVE, true).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public WaterMeterResponse updateMeterStatus(Long meterId, String statusStr) {
        if (statusStr == null || statusStr.isBlank()) {
            throw new ApiException("Meter status is required", HttpStatus.BAD_REQUEST);
        }

        MeterStatus newStatus;
        try {
            newStatus = MeterStatus.valueOf(statusStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException("Invalid status. Use ACTIVE, INACTIVE, or FAULTY.", HttpStatus.BAD_REQUEST);
        }

        WaterMeter meter = waterMeterRepository.findById(meterId)
                .orElseThrow(() -> new ResourceNotFoundException("WaterMeter", "id", meterId));

        meter.setStatus(newStatus);
        return mapToResponse(waterMeterRepository.save(meter));
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public WaterMeterResponse updateLastReading(Long meterId, UpdateLastReadingRequest request) {
        WaterMeter meter = waterMeterRepository.findById(meterId)
                .orElseThrow(() -> new ResourceNotFoundException("WaterMeter", "id", meterId));

        if (meter.getLastReadingDate() == null || !request.getLastReadingDate().isBefore(meter.getLastReadingDate())) {
            meter.setLastReadingValue(request.getLastReadingValue());
            meter.setLastReadingDate(request.getLastReadingDate());
        }
        return mapToResponse(waterMeterRepository.save(meter));
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public void markMeterFaultyByResidentId(Long residentId) {
        householdRepository.findByResidentId(residentId).ifPresent(household -> {
            WaterMeter meter = household.getWaterMeter();
            if (meter != null) {
                meter.setStatus(MeterStatus.FAULTY);
                waterMeterRepository.save(meter);
            }
        });
    }

    private WaterMeterResponse mapToResponse(WaterMeter meter) {
        return WaterMeterResponse.builder()
                .id(meter.getId())
                .meterNumber(meter.getMeterNumber())
                .installationDate(meter.getInstallationDate())
                .status(meter.getStatus())
                .isVirtual(meter.getIsVirtual())
                .lastReadingValue(meter.getLastReadingValue())
                .lastReadingDate(meter.getLastReadingDate())
                .householdId(meter.getHousehold().getId())
                .apartmentId(meter.getHousehold().getApartment().getId())
                .flatNumber(meter.getHousehold().getFlatNumber())
                .build();
    }
}