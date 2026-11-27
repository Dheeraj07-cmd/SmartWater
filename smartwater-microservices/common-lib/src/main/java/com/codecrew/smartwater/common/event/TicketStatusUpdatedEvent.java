package com.codecrew.smartwater.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketStatusUpdatedEvent {
    private Long ticketId;
    private Long residentId;
    private String residentName;
    private String residentEmail;
    private String issueType;
    private String previousStatus;
    private String newStatus;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}