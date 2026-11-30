package com.codecrew.smartwater.notification.kafka;

import com.codecrew.smartwater.common.event.*;
import com.codecrew.smartwater.notification.dto.response.NotificationPushDto;
import com.codecrew.smartwater.notification.service.EmailService;
import com.codecrew.smartwater.notification.service.WebSocketPushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Component
public class NotificationEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NotificationEventConsumer.class);

    private final EmailService emailService;
    private final WebSocketPushService webSocketPushService;

    public NotificationEventConsumer(EmailService emailService,
                                     WebSocketPushService webSocketPushService) {
        this.emailService = emailService;
        this.webSocketPushService = webSocketPushService;
    }

    @KafkaListener(topics = KafkaTopics.LEAK_DETECTED, groupId = "notification-service-group")
    public void handleLeakDetected(LeakDetectedEvent event) {
        logger.info("Consumed '{}' (alertId={}, email={})",
                KafkaTopics.LEAK_DETECTED, event.getAlertId(), event.getResidentEmail());

        emailService.sendAlertEmail(
                event.getResidentEmail(),
                event.getResidentName(),
                event.getSubject(),
                event.getMessage()
        );

        NotificationPushDto push = NotificationPushDto.builder()
                .type("LEAK_ALERT")
                .title(event.getSubject() != null ? event.getSubject() : "Water Usage Alert")
                .message(event.getMessage())
                .severity("POTENTIAL_LEAK".equalsIgnoreCase(event.getAlertType()) ? "CRITICAL" : "WARNING")
                .referenceId(event.getAlertId())
                .data(Map.of(
                        "householdId", event.getHouseholdId() != null ? event.getHouseholdId() : 0L,
                        "alertType", event.getAlertType() != null ? event.getAlertType() : "HIGH_USAGE"
                ))
                .build();

        // Push to both the affected resident and live Admin Leak Center
        webSocketPushService.sendToUser(event.getResidentEmail(), push);
        webSocketPushService.broadcastToTopic("/topic/admin/alerts", push);
    }

    @KafkaListener(topics = KafkaTopics.PASSWORD_RESET_REQUESTED, groupId = "notification-service-group")
    public void handlePasswordResetRequested(PasswordResetRequestedEvent event) {
        logger.info("Consumed '{}' for {}", KafkaTopics.PASSWORD_RESET_REQUESTED, event.getEmail());
        emailService.sendPasswordResetEmail(
                event.getEmail(),
                event.getFirstName(),
                event.getResetUrl()
        );
    }

    @KafkaListener(topics = KafkaTopics.USER_REGISTERED, groupId = "notification-service-group")
    public void handleUserRegistered(UserRegisteredEvent event) {
        logger.info("Consumed '{}' for {} ({})",
                KafkaTopics.USER_REGISTERED, event.getEmail(), event.getRole());
        emailService.sendWelcomeEmail(event.getEmail(), event.getFirstName());
    }

    @KafkaListener(topics = KafkaTopics.INVOICE_GENERATED, groupId = "notification-service-group")
    public void handleInvoiceGenerated(InvoiceGeneratedEvent event) {
        logger.info("Consumed '{}' ({} for flat {})",
                KafkaTopics.INVOICE_GENERATED, event.getInvoiceNumber(), event.getFlatNumber());

        if (event.getResidentEmail() == null || event.getResidentEmail().isBlank()) {
            logger.debug("Vacant flat for invoice {}; skipping notifications.", event.getInvoiceNumber());
            return;
        }

        String totalFormatted = formatDecimal(event.getTotalAmount(), 2);

        emailService.sendInvoiceGeneratedEmail(
                event.getResidentEmail(),
                event.getResidentName(),
                event.getInvoiceNumber(),
                event.getFlatNumber(),
                event.getCycleName(),
                formatDecimal(event.getConsumptionKl(), 3),
                formatDecimal(event.getMeteredCharge(), 2),
                formatDecimal(event.getSharedAreaCharge(), 2),
                totalFormatted,
                event.getDueDate() != null ? event.getDueDate().toString() : "N/A"
        );

        NotificationPushDto push = NotificationPushDto.builder()
                .type("INVOICE_READY")
                .title("New Water Invoice Ready")
                .message("Invoice " + event.getInvoiceNumber() + " (" + event.getCycleName() + ") for INR " + totalFormatted + " is ready to download.")
                .severity("INFO")
                .referenceId(event.getInvoiceId())
                .data(Map.of(
                        "invoiceNumber", event.getInvoiceNumber(),
                        "totalAmount", totalFormatted,
                        "dueDate", event.getDueDate() != null ? event.getDueDate().toString() : "N/A"
                ))
                .build();

        webSocketPushService.sendToUser(event.getResidentEmail(), push);
    }

    @KafkaListener(topics = KafkaTopics.TICKET_CREATED, groupId = "notification-service-group")
    public void handleTicketCreated(TicketCreatedEvent event) {
        logger.info("Consumed '{}' (ticketId={}, type={})",
                KafkaTopics.TICKET_CREATED, event.getTicketId(), event.getIssueType());

        emailService.sendSupportTicketAdminEmail(
                event.getTicketId(),
                event.getResidentName(),
                event.getResidentEmail(),
                event.getIssueType(),
                event.getDescription()
        );

        NotificationPushDto push = NotificationPushDto.builder()
                .type("TICKET_CREATED")
                .title("New Support Ticket #" + event.getTicketId())
                .message(event.getResidentName() + " reported [" + event.getIssueType() + "]: " + event.getDescription())
                .severity("METER_FAULT".equalsIgnoreCase(event.getIssueType()) ? "WARNING" : "INFO")
                .referenceId(event.getTicketId())
                .data(Map.of(
                        "issueType", event.getIssueType(),
                        "residentEmail", event.getResidentEmail() != null ? event.getResidentEmail() : ""
                ))
                .build();

        webSocketPushService.broadcastToTopic("/topic/admin/tickets", push);
    }

    @KafkaListener(topics = KafkaTopics.TICKET_STATUS_UPDATED, groupId = "notification-service-group")
    public void handleTicketStatusUpdated(TicketStatusUpdatedEvent event) {
        logger.info("Consumed '{}' (ticketId={}, {} -> {})",
                KafkaTopics.TICKET_STATUS_UPDATED, event.getTicketId(), event.getPreviousStatus(), event.getNewStatus());

        NotificationPushDto push = NotificationPushDto.builder()
                .type("TICKET_UPDATED")
                .title("Support Ticket #" + event.getTicketId() + " Updated")
                .message("Your " + event.getIssueType() + " ticket status changed from "
                        + event.getPreviousStatus() + " to " + event.getNewStatus() + ".")
                .severity("RESOLVED".equalsIgnoreCase(event.getNewStatus()) ? "SUCCESS" : "INFO")
                .referenceId(event.getTicketId())
                .data(Map.of(
                        "previousStatus", event.getPreviousStatus(),
                        "newStatus", event.getNewStatus()
                ))
                .build();

        webSocketPushService.sendToUser(event.getResidentEmail(), push);
    }

    @KafkaListener(topics = KafkaTopics.ANNOUNCEMENT_PUBLISHED, groupId = "notification-service-group")
    public void handleAnnouncementPublished(AnnouncementPublishedEvent event) {
        logger.info("Consumed '{}' (id={}, title='{}')",
                KafkaTopics.ANNOUNCEMENT_PUBLISHED, event.getAnnouncementId(), event.getTitle());

        NotificationPushDto push = NotificationPushDto.builder()
                .type("ANNOUNCEMENT")
                .title(event.getTitle())
                .message(event.getDescription())
                .severity("INFO")
                .referenceId(event.getAnnouncementId())
                .build();

        webSocketPushService.broadcastToTopic("/topic/announcements", push);
    }

    @KafkaListener(topics = KafkaTopics.METER_READING_CREATED, groupId = "notification-service-group")
    public void handleMeterReadingCreated(MeterReadingCreatedEvent event) {
        logger.info("Consumed '{}' (meter={}, +{} kL)",
                KafkaTopics.METER_READING_CREATED, event.getMeterNumber(), event.getConsumption());

        NotificationPushDto push = NotificationPushDto.builder()
                .type("METER_READING")
                .title("Live Meter Tick: " + event.getMeterNumber())
                .message("Recorded " + formatDecimal(event.getConsumption(), 3) + " kL on " + event.getReadingDate())
                .severity("INFO")
                .referenceId(event.getLogId())
                .data(Map.of(
                        "meterId", event.getMeterId() != null ? event.getMeterId() : 0L,
                        "meterNumber", event.getMeterNumber() != null ? event.getMeterNumber() : "",
                        "householdId", event.getHouseholdId() != null ? event.getHouseholdId() : 0L,
                        "consumptionKl", event.getConsumption() != null ? event.getConsumption() : BigDecimal.ZERO,
                        "currentReadingKl", event.getCurrentReading() != null ? event.getCurrentReading() : BigDecimal.ZERO,
                        "readingDate", event.getReadingDate() != null ? event.getReadingDate().toString() : ""
                ))
                .build();

        // Admin live dashboard feed
        webSocketPushService.broadcastToTopic("/topic/admin/readings", push);

        // Resident flat-specific live usage counter
        if (event.getHouseholdId() != null) {
            webSocketPushService.broadcastToTopic("/topic/household/" + event.getHouseholdId() + "/usage", push);
        }
    }

    @KafkaListener(topics = KafkaTopics.BILLING_CYCLE_CLOSED, groupId = "notification-service-group")
    public void handleBillingCycleClosed(BillingCycleClosedEvent event) {
        logger.info("Consumed '{}' — Cycle '{}' finalized with {} invoices.",
                KafkaTopics.BILLING_CYCLE_CLOSED, event.getCycleName(), event.getInvoicesGeneratedCount());

        NotificationPushDto push = NotificationPushDto.builder()
                .type("BILLING_CYCLE_CLOSED")
                .title("Billing Cycle Finalized: " + event.getCycleName())
                .message(event.getInvoicesGeneratedCount() + " invoices have been generated for " + event.getCycleName() + ".")
                .severity("SUCCESS")
                .referenceId(event.getCycleId())
                .build();

        webSocketPushService.broadcastToTopic("/topic/announcements", push);
    }

    private String formatDecimal(BigDecimal value, int scale) {
        return value != null ? value.setScale(scale, RoundingMode.HALF_UP).toPlainString() : "0.00";
    }
}