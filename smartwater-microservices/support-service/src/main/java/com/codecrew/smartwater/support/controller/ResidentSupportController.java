package com.codecrew.smartwater.support.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.support.dto.request.SupportTicketRequest;
import com.codecrew.smartwater.support.dto.response.SupportTicketResponse;
import com.codecrew.smartwater.support.service.SupportTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/resident")
@Tag(name = "Resident Support", description = "Submit and track resident support tickets")
@SecurityRequirement(name = "BearerAuth")
public class ResidentSupportController {

    private final SupportTicketService supportTicketService;

    public ResidentSupportController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @PostMapping("/support")
    @Operation(summary = "Submit a support ticket regarding meter issues, leaks, or billing")
    public ResponseEntity<ApiResponse<SupportTicketResponse>> submitSupportTicket(
            @Valid @RequestBody SupportTicketRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Support ticket submitted successfully.",
                        supportTicketService.createSupportTicket(request, authentication.getName())));
    }

    @GetMapping("/support")
    @Operation(summary = "Get all support tickets submitted by the logged-in resident")
    public ResponseEntity<ApiResponse<List<SupportTicketResponse>>> getMySupportTickets(
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                supportTicketService.getResidentTickets(authentication.getName())));
    }
}