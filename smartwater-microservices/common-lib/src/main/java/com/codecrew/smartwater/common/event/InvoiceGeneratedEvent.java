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
public class InvoiceGeneratedEvent {
    private Long invoiceId;
    private String invoiceNumber;
    private Long householdId;
    private String flatNumber;
    private String cycleName;
    private String residentName;
    private String residentEmail;
    private BigDecimal consumptionKl;
    private BigDecimal meteredCharge;
    private BigDecimal sharedAreaCharge;
    private BigDecimal totalAmount;
    private LocalDate dueDate;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}