package com.codecrew.smartwater.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeterReadingCreatedEvent {
    private Long logId;
    private Long meterId;
    private String meterNumber;
    private Long householdId;
    private Long apartmentId;
    private LocalDate readingDate;
    private BigDecimal currentReading;
    private BigDecimal consumption;
    private String readingSource;
    private Boolean isSimulated;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}