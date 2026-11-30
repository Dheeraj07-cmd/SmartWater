package com.codecrew.smartwater.support.ai;

import com.codecrew.smartwater.support.dto.request.SupportTicketRequest;
import com.codecrew.smartwater.support.dto.response.SupportTicketResponse;
import com.codecrew.smartwater.support.service.SupportTicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Instantiated per-request with the authenticated resident's email so the AI cannot
 * create tickets on behalf of any other user.
 */
public class SupportTicketTools {

    private static final Logger logger = LoggerFactory.getLogger(SupportTicketTools.class);

    private final SupportTicketService supportTicketService;
    private final String authenticatedUserEmail;

    public SupportTicketTools(SupportTicketService supportTicketService, String authenticatedUserEmail) {
        this.supportTicketService = supportTicketService;
        this.authenticatedUserEmail = authenticatedUserEmail;
    }

    @Tool(description = "Create a support ticket for the logged-in resident when they explicitly ask to report a water meter fault, water leak, billing issue, or other maintenance problem. Only call this when the user asks to report or open a ticket.")
    public String createSupportTicket(
            @ToolParam(description = "Category of the issue. Must be one of: METER_FAULT, LEAK_REPORT, BILLING, OTHER")
            String issueType,
            @ToolParam(description = "Clear, concise summary of the resident's problem")
            String description) {

        logger.info("AI Tool invoked: createSupportTicket(issueType={}, email={})", issueType, authenticatedUserEmail);

        SupportTicketRequest request = new SupportTicketRequest();
        request.setIssueType(issueType != null ? issueType.trim().toUpperCase() : "OTHER");
        request.setDescription(description != null ? description.trim() : "Issue reported via SmartWater AI Assistant");

        SupportTicketResponse created = supportTicketService.createSupportTicket(request, authenticatedUserEmail);
        return String.format("Support ticket #%d has been created successfully (Category: %s, Status: %s).",
                created.getId(), created.getIssueType(), created.getStatus());
    }
}