package com.codecrew.smartwater.billing.controller;

import com.codecrew.smartwater.billing.dto.response.InvoiceResponse;
import com.codecrew.smartwater.billing.dto.response.TariffPlanResponse;
import com.codecrew.smartwater.billing.service.BillingEngineService;
import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Hidden
@RestController
@RequestMapping("/api/v1/internal/billing")
public class InternalBillingController {

    private final BillingEngineService billingEngineService;

    public InternalBillingController(BillingEngineService billingEngineService) {
        this.billingEngineService = billingEngineService;
    }

    @GetMapping("/apartment/{apartmentId}/summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getApartmentBillingSummary(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.getApartmentBillingSummary(apartmentId)));
    }

    @GetMapping("/apartment/{apartmentId}/active-tariff")
    public ResponseEntity<ApiResponse<TariffPlanResponse>> getActiveTariff(@PathVariable Long apartmentId) {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.getActiveTariffForApartment(apartmentId)));
    }

    @GetMapping("/household/{householdId}/invoices")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getInvoicesByHousehold(
            @PathVariable Long householdId) {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.getInvoicesByHouseholdId(householdId)));
    }
}