package com.codecrew.smartwater.meterdata.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.meterdata.dto.response.WaterUsageLogResponse;
import com.codecrew.smartwater.meterdata.service.WaterUsageService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Hidden
@RestController
@RequestMapping("/api/v1/internal/usage")
public class InternalUsageController {

    private final WaterUsageService waterUsageService;

    public InternalUsageController(WaterUsageService waterUsageService) {
        this.waterUsageService = waterUsageService;
    }

    @GetMapping("/totals-by-meter")
    public ResponseEntity<ApiResponse<Map<Long, BigDecimal>>> getTotalsByMeter(
            @RequestParam Long apartmentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success(
                waterUsageService.getTotalsByMeterForApartment(apartmentId, startDate, endDate)));
    }

    @GetMapping("/meter/{meterId}")
    public ResponseEntity<ApiResponse<List<WaterUsageLogResponse>>> getLogsByMeter(
            @PathVariable Long meterId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success(
                waterUsageService.getUsageLogsByMeter(meterId, startDate, endDate)));
    }

    @GetMapping("/meter/{meterId}/sum")
    public ResponseEntity<ApiResponse<BigDecimal>> getSumByMeter(
            @PathVariable Long meterId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success(
                waterUsageService.getTotalConsumptionByMeter(meterId, startDate, endDate)));
    }
}