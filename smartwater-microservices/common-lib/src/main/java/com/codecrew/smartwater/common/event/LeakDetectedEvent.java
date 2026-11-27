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
public class LeakDetectedEvent {
    private Long alertId;
    private Long householdId;
    private Long residentId;
    private String residentName;
    private String residentEmail;
    private String alertType;
    private String subject;
    private String message;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}