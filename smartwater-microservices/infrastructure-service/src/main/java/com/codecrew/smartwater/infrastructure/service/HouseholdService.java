package com.codecrew.smartwater.infrastructure.service;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.infrastructure.dto.request.HouseholdRequest;
import com.codecrew.smartwater.infrastructure.dto.response.HouseholdResponse;
import com.codecrew.smartwater.infrastructure.dto.response.HouseholdSummaryDto;
import com.codecrew.smartwater.infrastructure.dto.response.ResidentDirectoryResponse;
import com.codecrew.smartwater.infrastructure.model.Apartment;
import com.codecrew.smartwater.infrastructure.model.Household;
import com.codecrew.smartwater.infrastructure.model.WaterMeter;
import com.codecrew.smartwater.infrastructure.repository.ApartmentRepository;
import com.codecrew.smartwater.infrastructure.repository.HouseholdRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class HouseholdService {

    private static final Logger logger = LoggerFactory.getLogger(HouseholdService.class);

    private final HouseholdRepository householdRepository;
    private final ApartmentRepository apartmentRepository;
    private final RestClient restClient;

    public HouseholdService(HouseholdRepository householdRepository,
                            ApartmentRepository apartmentRepository,
                            RestClient.Builder loadBalancedRestClientBuilder) {
        this.householdRepository = householdRepository;
        this.apartmentRepository = apartmentRepository;
        this.restClient = loadBalancedRestClientBuilder.build();
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public HouseholdResponse createHousehold(HouseholdRequest request) {
        if (householdRepository.existsByApartmentIdAndFlatNumber(request.getApartmentId(), request.getFlatNumber())) {
            throw new ApiException("Flat number already exists in this apartment", HttpStatus.BAD_REQUEST);
        }

        Apartment apartment = apartmentRepository.findById(request.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Apartment", "id", request.getApartmentId()));

        Household household = Household.builder()
                .flatNumber(request.getFlatNumber())
                .floor(request.getFloor())
                .areaSqFt(request.getAreaSqFt())
                .occupantsCount(request.getOccupantsCount())
                .apartment(apartment)
                .build();

        return mapToResponse(householdRepository.save(household), Collections.emptyMap());
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public HouseholdResponse assignResident(Long householdId, Long residentId) {
        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new ResourceNotFoundException("Household", "id", householdId));

        if (household.getResidentId() != null) {
            throw new ApiException("This flat already has a resident assigned.", HttpStatus.BAD_REQUEST);
        }

        if (householdRepository.findByResidentId(residentId).isPresent()) {
            throw new ApiException("This resident is already assigned to another flat.", HttpStatus.BAD_REQUEST);
        }

        UserDto user = fetchUserById(residentId);
        if (user == null) {
            throw new ResourceNotFoundException("User", "id", residentId);
        }

        household.setResidentId(user.getId());
        Household updated = householdRepository.save(household);

        return mapToResponse(updated, Map.of(user.getId(), user));
    }

    @CacheEvict(value = "dashboardStats", allEntries = true)
    @Transactional
    public HouseholdResponse unassignResident(Long householdId) {
        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new ResourceNotFoundException("Household", "id", householdId));

        if (household.getResidentId() == null) {
            throw new ApiException("No resident is currently assigned to this flat.", HttpStatus.BAD_REQUEST);
        }

        household.setResidentId(null);
        Household updated = householdRepository.save(household);
        return mapToResponse(updated, Collections.emptyMap());
    }

    @Transactional(readOnly = true)
    public List<ResidentDirectoryResponse> getUnassignedResidents() {
        Set<Long> assignedUserIds = householdRepository.findAll().stream()
                .map(Household::getResidentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return fetchAllActiveResidents().stream()
                .filter(u -> !assignedUserIds.contains(u.getId()))
                .map(u -> ResidentDirectoryResponse.builder()
                        .id(u.getId())
                        .firstName(u.getFirstName())
                        .lastName(u.getLastName())
                        .email(u.getEmail())
                        .phoneNumber(u.getPhoneNumber())
                        .profilePhotoUrl(u.getProfilePhotoUrl())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ResidentDirectoryResponse> getAllResidents() {
        Map<Long, Household> residentHouseholdMap = householdRepository.findAll().stream()
                .filter(h -> h.getResidentId() != null)
                .collect(Collectors.toMap(
                        Household::getResidentId,
                        Function.identity(),
                        (existing, replacement) -> existing
                ));

        return fetchAllActiveResidents().stream()
                .map(u -> {
                    Household h = residentHouseholdMap.get(u.getId());
                    WaterMeter meter = (h != null) ? h.getWaterMeter() : null;

                    return ResidentDirectoryResponse.builder()
                            .id(u.getId())
                            .firstName(u.getFirstName())
                            .lastName(u.getLastName())
                            .email(u.getEmail())
                            .role(u.getRole() != null ? u.getRole().name() : null)
                            .phoneNumber(u.getPhoneNumber())
                            .profilePhotoUrl(u.getProfilePhotoUrl())
                            .apartmentName(h != null && h.getApartment() != null ? h.getApartment().getName() : null)
                            .flatNumber(h != null ? h.getFlatNumber() : null)
                            .areaSqFt(h != null ? h.getAreaSqFt() : null)
                            .meterNumber(meter != null ? meter.getMeterNumber() : null)
                            .meterStatus(meter != null && meter.getStatus() != null ? meter.getStatus().name() : null)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<HouseholdResponse> getHouseholdsByApartment(Long apartmentId) {
        Map<Long, UserDto> residentMap = fetchAllActiveResidents().stream()
                .collect(Collectors.toMap(UserDto::getId, Function.identity(), (a, b) -> a));

        return householdRepository.findByApartmentId(apartmentId).stream()
                .map(h -> mapToResponse(h, residentMap))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<HouseholdSummaryDto> getAllHouseholdSummaries() {
        return householdRepository.findAll().stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());
    }

    // ==================== Internal Service-to-Service Methods ====================

    @Transactional(readOnly = true)
    public HouseholdSummaryDto getHouseholdSummaryByResidentId(Long residentId) {
        Household household = householdRepository.findByResidentId(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Household", "residentId", residentId));
        return mapToSummaryDto(household);
    }

    @Transactional(readOnly = true)
    public HouseholdSummaryDto getHouseholdSummaryById(Long householdId) {
        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new ResourceNotFoundException("Household", "id", householdId));
        return mapToSummaryDto(household);
    }

    @Transactional(readOnly = true)
    public List<HouseholdSummaryDto> getHouseholdSummariesByApartment(Long apartmentId) {
        return householdRepository.findByApartmentId(apartmentId).stream()
                .map(this::mapToSummaryDto)
                .collect(Collectors.toList());
    }

    private HouseholdSummaryDto mapToSummaryDto(Household household) {
        WaterMeter meter = household.getWaterMeter();
        return HouseholdSummaryDto.builder()
                .householdId(household.getId())
                .apartmentId(household.getApartment().getId())
                .apartmentName(household.getApartment().getName())
                .residentId(household.getResidentId())
                .flatNumber(household.getFlatNumber())
                .areaSqFt(household.getAreaSqFt())
                .occupantsCount(household.getOccupantsCount())
                .meterId(meter != null ? meter.getId() : null)
                .meterNumber(meter != null ? meter.getMeterNumber() : null)
                .meterStatus(meter != null && meter.getStatus() != null ? meter.getStatus().name() : null)
                .build();
    }

    private HouseholdResponse mapToResponse(Household household, Map<Long, UserDto> residentMap) {
        UserDto resident = household.getResidentId() != null ? residentMap.get(household.getResidentId()) : null;
        String residentName = resident != null
                ? (resident.getFirstName() + " " + resident.getLastName()).trim()
                : null;

        return HouseholdResponse.builder()
                .id(household.getId())
                .flatNumber(household.getFlatNumber())
                .floor(household.getFloor())
                .areaSqFt(household.getAreaSqFt())
                .occupantsCount(household.getOccupantsCount())
                .apartmentId(household.getApartment().getId())
                .residentId(household.getResidentId())
                .residentName(residentName)
                .meterId(household.getWaterMeter() != null ? household.getWaterMeter().getId() : null)
                .meterNumber(household.getWaterMeter() != null ? household.getWaterMeter().getMeterNumber() : null)
                .build();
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
}