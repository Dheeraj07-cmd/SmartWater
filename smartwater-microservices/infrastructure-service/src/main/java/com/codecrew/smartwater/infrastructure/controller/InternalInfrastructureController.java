package com.codecrew.smartwater.infrastructure.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.infrastructure.dto.request.UpdateLastReadingRequest;
import com.codecrew.smartwater.infrastructure.dto.response.ApartmentResponse;
import com.codecrew.smartwater.infrastructure.dto.response.HouseholdSummaryDto;
import com.codecrew.smartwater.infrastructure.dto.response.WaterMeterResponse;
import com.codecrew.smartwater.infrastructure.service.ApartmentService;
import com.codecrew.smartwater.infrastructure.service.HouseholdService;
import com.codecrew.smartwater.infrastructure.service.WaterMeterService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Hidden
@RestController
@RequestMapping("/api/v1/internal")
public class InternalInfrastructureController {

    private final ApartmentService apartmentService;
    private final HouseholdService householdService;
    private final WaterMeterService waterMeterService;

    public InternalInfrastructureController(ApartmentService apartmentService,
                                            HouseholdService householdService,
                                            WaterMeterService waterMeterService) {
        this.apartmentService = apartmentService;
        this.householdService = householdService;
        this.waterMeterService = waterMeterService;
    }

    @GetMapping("/apartments/{id}")
    public ResponseEntity<ApiResponse<ApartmentResponse>> getApartmentById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(apartmentService.getApartmentById(id)));
    }

    @GetMapping("/households/by-resident/{residentId}")
    public ResponseEntity<ApiResponse<HouseholdSummaryDto>> getHouseholdByResident(@PathVariable Long residentId) {
        return ResponseEntity.ok(ApiResponse.success(householdService.getHouseholdSummaryByResidentId(residentId)));
    }

    @GetMapping("/households/{householdId}")
    public ResponseEntity<ApiResponse<HouseholdSummaryDto>> getHouseholdById(@PathVariable Long householdId) {
        return ResponseEntity.ok(ApiResponse.success(householdService.getHouseholdSummaryById(householdId)));
    }

    @GetMapping("/households/by-apartment/{apartmentId}")
    public ResponseEntity<ApiResponse<List<HouseholdSummaryDto>>> getHouseholdsByApartment(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(householdService.getHouseholdSummariesByApartment(apartmentId)));
    }

    @GetMapping("/meters/{meterId}")
    public ResponseEntity<ApiResponse<WaterMeterResponse>> getMeterById(@PathVariable Long meterId) {
        return ResponseEntity.ok(ApiResponse.success(waterMeterService.getMeterById(meterId)));
    }

    @GetMapping("/meters/by-number/{meterNumber}")
    public ResponseEntity<ApiResponse<WaterMeterResponse>> getMeterByNumber(@PathVariable String meterNumber) {
        return ResponseEntity.ok(ApiResponse.success(waterMeterService.getMeterByNumber(meterNumber)));
    }

    @GetMapping("/meters/active-virtual")
    public ResponseEntity<ApiResponse<List<WaterMeterResponse>>> getActiveVirtualMeters() {
        return ResponseEntity.ok(ApiResponse.success(waterMeterService.getActiveVirtualMeters()));
    }

    @PatchMapping("/meters/{meterId}/last-reading")
    public ResponseEntity<ApiResponse<WaterMeterResponse>> updateLastReading(
            @PathVariable Long meterId,
            @Valid @RequestBody UpdateLastReadingRequest request) {
        return ResponseEntity.ok(ApiResponse.success(waterMeterService.updateLastReading(meterId, request)));
    }

    @PatchMapping("/meters/by-resident/{residentId}/mark-faulty")
    public ResponseEntity<ApiResponse<String>> markMeterFaultyByResident(@PathVariable Long residentId) {
        waterMeterService.markMeterFaultyByResidentId(residentId);
        return ResponseEntity.ok(ApiResponse.success("Meter marked as FAULTY", null));
    }

    @GetMapping("/households")
    public ResponseEntity<ApiResponse<List<HouseholdSummaryDto>>> getAllHouseholds() {
        return ResponseEntity.ok(ApiResponse.success(householdService.getAllHouseholdSummaries()));
    }
}