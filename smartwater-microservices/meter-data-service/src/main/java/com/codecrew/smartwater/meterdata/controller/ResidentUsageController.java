package com.codecrew.smartwater.meterdata.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.meterdata.dto.response.WaterUsageLogResponse;
import com.codecrew.smartwater.meterdata.service.WaterUsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/resident")
@Tag(name = "Resident Water Usage", description = "Resident water consumption history")
@SecurityRequirement(name = "BearerAuth")
public class ResidentUsageController {

    private final WaterUsageService waterUsageService;

    public ResidentUsageController(WaterUsageService waterUsageService) {
        this.waterUsageService = waterUsageService;
    }

    @GetMapping("/usage")
    @Operation(summary = "Get water usage logs for the logged-in resident within a date range")
    public ResponseEntity<ApiResponse<List<WaterUsageLogResponse>>> getUsageHistory(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(ApiResponse.success(
                waterUsageService.getResidentUsageHistory(authentication.getName(), startDate, endDate)));
    }
}