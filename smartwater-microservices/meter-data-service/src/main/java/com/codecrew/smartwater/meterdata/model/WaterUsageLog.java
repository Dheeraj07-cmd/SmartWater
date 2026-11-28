package com.codecrew.smartwater.meterdata.model;

import com.codecrew.smartwater.common.enums.ReadingSource;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "water_usage_logs",
        uniqueConstraints = @UniqueConstraint(name = "uk_meter_reading_date", columnNames = {"meter_id", "reading_date"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaterUsageLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meter_id", nullable = false)
    private Long meterId;

    @Column(name = "reading_date", nullable = false)
    private LocalDate readingDate;

    @Column(name = "current_reading", nullable = false, precision = 12, scale = 3)
    private BigDecimal currentReading;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal consumption;

    @Enumerated(EnumType.STRING)
    @Column(name = "reading_source", nullable = false, length = 50)
    private ReadingSource readingSource;

    @Column(name = "is_simulated", nullable = false)
    @Builder.Default
    private Boolean isSimulated = false;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}