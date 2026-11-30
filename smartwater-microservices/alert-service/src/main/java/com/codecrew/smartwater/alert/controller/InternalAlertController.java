package com.codecrew.smartwater.alert.controller;

import com.codecrew.smartwater.alert.dto.response.AdminAlertOverviewResponse;
import com.codecrew.smartwater.alert.service.AlertEngineService;
import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Hidden
@RestController
@RequestMapping("/api/v1/internal/alerts")
public class InternalAlertController {

    private final AlertEngineService alertEngineService;

    public InternalAlertController(AlertEngineService alertEngineService) {
        this.alertEngineService = alertEngineService;
    }

    @PostMapping("/trigger")
    public ResponseEntity<ApiResponse<String>> triggerAnomalyScan() {
        alertEngineService.runDailyAnomalyDetection();
        return ResponseEntity.ok(ApiResponse.success("Anomaly detection scan completed successfully.", null));
    }

    @GetMapping("/apartment/{apartmentId}")
    public ResponseEntity<ApiResponse<List<AdminAlertOverviewResponse>>> getApartmentAlerts(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(alertEngineService.getActiveApartmentAlerts(apartmentId)));
    }

    @GetMapping("/apartment/{apartmentId}/unread-count")
    public ResponseEntity<ApiResponse<Long>> getUnreadCount(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(alertEngineService.getUnreadAlertCountByApartment(apartmentId)));
    }

    @GetMapping("/household/{householdId}")
    public ResponseEntity<ApiResponse<List<com.codecrew.smartwater.alert.dto.response.UsageAlertResponse>>> getHouseholdAlerts(
            @PathVariable Long householdId) {
        return ResponseEntity.ok(ApiResponse.success(alertEngineService.getAlertsByHouseholdId(householdId)));
    }
}