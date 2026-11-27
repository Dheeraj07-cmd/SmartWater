package com.codecrew.smartwater.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCycleClosedEvent {
    private Long cycleId;
    private Long apartmentId;
    private String cycleName;
    private LocalDate startDate;
    private LocalDate endDate;
    private int invoicesGeneratedCount;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}