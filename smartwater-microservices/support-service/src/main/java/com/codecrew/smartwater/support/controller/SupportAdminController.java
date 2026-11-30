package com.codecrew.smartwater.support.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.support.dto.response.SupportTicketResponse;
import com.codecrew.smartwater.support.service.SupportTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/support-tickets")
@Tag(name = "Admin Helpdesk", description = "View and resolve resident support tickets (Admin only)")
@SecurityRequirement(name = "BearerAuth")
public class SupportAdminController {

    private final SupportTicketService supportTicketService;

    public SupportAdminController(SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @GetMapping
    @Operation(summary = "Get all support tickets across the apartment")
    public ResponseEntity<ApiResponse<List<SupportTicketResponse>>> getAllSupportTickets() {
        return ResponseEntity.ok(ApiResponse.success(supportTicketService.getAllSupportTickets()));
    }

    @PatchMapping("/{ticketId}/status")
    @Operation(summary = "Update the status of a support ticket (OPEN, IN_PROGRESS, RESOLVED, CLOSED)")
    public ResponseEntity<ApiResponse<SupportTicketResponse>> updateTicketStatus(
            @PathVariable Long ticketId,
            @RequestBody(required = false) Map<String, String> payload) {
        String newStatus = payload != null ? payload.get("status") : null;
        return ResponseEntity.ok(ApiResponse.success(
                "Ticket status updated successfully",
                supportTicketService.updateTicketStatus(ticketId, newStatus)));
    }
}