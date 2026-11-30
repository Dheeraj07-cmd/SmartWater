package com.codecrew.smartwater.notification.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationPushDto {
    private String type;        // LEAK_ALERT, INVOICE_READY, TICKET_CREATED, TICKET_UPDATED, ANNOUNCEMENT, METER_READING, BILLING_CYCLE_CLOSED
    private String title;
    private String message;
    private String severity;    // INFO, WARNING, CRITICAL, SUCCESS
    private Long referenceId;
    private Map<String, Object> data;
    @Builder.Default
    private Instant timestamp = Instant.now();
}