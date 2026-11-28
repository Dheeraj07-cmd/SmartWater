package com.codecrew.smartwater.billing.controller;

import com.codecrew.smartwater.billing.dto.request.BillingCycleRequest;
import com.codecrew.smartwater.billing.dto.request.BulkPurchaseRequest;
import com.codecrew.smartwater.billing.dto.request.TariffPlanRequest;
import com.codecrew.smartwater.billing.dto.response.BillingCycleResponse;
import com.codecrew.smartwater.billing.dto.response.BulkPurchaseResponse;
import com.codecrew.smartwater.billing.dto.response.InvoiceResponse;
import com.codecrew.smartwater.billing.dto.response.TariffPlanResponse;
import com.codecrew.smartwater.billing.service.BillingEngineService;
import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/billing")
@Tag(name = "Admin Billing & Finance", description = "Endpoints for managing tariffs, billing cycles, bulk purchases, and invoices")
@SecurityRequirement(name = "BearerAuth")
public class BillingAdminController {

    private final BillingEngineService billingEngineService;

    public BillingAdminController(BillingEngineService billingEngineService) {
        this.billingEngineService = billingEngineService;
    }

    @PostMapping("/tariffs")
    @Operation(summary = "Create a tiered tariff pricing plan")
    public ResponseEntity<ApiResponse<TariffPlanResponse>> createTariffPlan(@Valid @RequestBody TariffPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(billingEngineService.createTariffPlan(request)));
    }

    @PostMapping("/cycles")
    @Operation(summary = "Open a new billing cycle period")
    public ResponseEntity<ApiResponse<BillingCycleResponse>> createBillingCycle(@Valid @RequestBody BillingCycleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(billingEngineService.createBillingCycle(request)));
    }

    @GetMapping("/apartments/{apartmentId}/cycles")
    @Operation(summary = "Get all billing cycles for an apartment")
    public ResponseEntity<ApiResponse<List<BillingCycleResponse>>> getCyclesByApartment(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.getCyclesByApartment(apartmentId)));
    }

    @PostMapping({"/purchases", "/bulk-purchases"})
    @Operation(summary = "Log a bulk water purchase (e.g., Water Tanker)")
    public ResponseEntity<ApiResponse<BulkPurchaseResponse>> addBulkPurchase(@Valid @RequestBody BulkPurchaseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(billingEngineService.addBulkPurchase(request)));
    }

    @PostMapping("/cycles/{id}/generate-invoices")
    @Operation(summary = "Generate invoices for a billing cycle (Closes the cycle)")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> generateInvoices(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Invoices generated successfully. Cycle is now finalized.",
                billingEngineService.generateInvoicesForCycle(id)));
    }

    @PostMapping("/trigger-alerts")
    @Operation(summary = "Manually trigger the daily anomaly and leak detection engine (delegates to alert-service)")
    public ResponseEntity<ApiResponse<String>> triggerAlertEngine() {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.triggerRemoteAlertScan(), null));
    }
}