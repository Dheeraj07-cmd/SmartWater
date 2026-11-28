package com.codecrew.smartwater.billing.controller;

import com.codecrew.smartwater.billing.dto.response.InvoiceResponse;
import com.codecrew.smartwater.billing.service.BillingEngineService;
import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/resident")
@Tag(name = "Resident Invoices", description = "Resident invoice history and PDF downloads")
@SecurityRequirement(name = "BearerAuth")
public class ResidentInvoiceController {

    private final BillingEngineService billingEngineService;

    public ResidentInvoiceController(BillingEngineService billingEngineService) {
        this.billingEngineService = billingEngineService;
    }

    @GetMapping("/invoices")
    @Operation(summary = "Get all invoices for the logged-in resident")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> getMyInvoices(Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(billingEngineService.getResidentInvoices(authentication.getName())));
    }

    @GetMapping({"/invoices/{invoiceId}/download", "/invoices/{invoiceId}/pdf"})
    @Operation(summary = "Download the itemized PDF invoice")
    public ResponseEntity<Resource> downloadInvoicePdf(
            @PathVariable Long invoiceId,
            Authentication authentication) {

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        BillingEngineService.PdfDownloadResult pdf =
                billingEngineService.getInvoicePdfResource(invoiceId, authentication.getName(), isAdmin);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pdf.fileName() + "\"")
                .body(pdf.resource());
    }
}