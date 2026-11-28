package com.codecrew.smartwater.billing.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "billing_usage_ledger",
        uniqueConstraints = @UniqueConstraint(name = "uk_billing_ledger_meter_date", columnNames = {"meter_id", "reading_date"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingUsageLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_log_id")
    private Long sourceLogId;

    @Column(name = "meter_id", nullable = false)
    private Long meterId;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "apartment_id", nullable = false)
    private Long apartmentId;

    @Column(name = "reading_date", nullable = false)
    private LocalDate readingDate;

    @Column(name = "consumption_kl", nullable = false, precision = 12, scale = 3)
    private BigDecimal consumptionKl;

    @Column(name = "recorded_at")
    @Builder.Default
    private Instant recordedAt = Instant.now();
}