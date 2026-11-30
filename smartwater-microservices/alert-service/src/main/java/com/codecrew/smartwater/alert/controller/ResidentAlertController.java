package com.codecrew.smartwater.alert.controller;

import com.codecrew.smartwater.alert.dto.response.UsageAlertResponse;
import com.codecrew.smartwater.alert.service.AlertEngineService;
import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/resident")
@Tag(name = "Resident Alerts", description = "Resident usage alerts and leak notifications")
@SecurityRequirement(name = "BearerAuth")
public class ResidentAlertController {

    private final AlertEngineService alertEngineService;

    public ResidentAlertController(AlertEngineService alertEngineService) {
        this.alertEngineService = alertEngineService;
    }

    @GetMapping("/alerts")
    @Operation(summary = "Get all alerts and notifications for the logged-in resident")
    public ResponseEntity<ApiResponse<List<UsageAlertResponse>>> getMyAlerts(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(alertEngineService.getResidentAlerts(authentication.getName())));
    }

    @PatchMapping("/alerts/{alertId}/read")
    @Operation(summary = "Mark a specific alert as read")
    public ResponseEntity<ApiResponse<String>> markAlertRead(
            @PathVariable Long alertId,
            Authentication authentication) {
        alertEngineService.markAlertAsRead(alertId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Alert marked as read.", null));
    }
}