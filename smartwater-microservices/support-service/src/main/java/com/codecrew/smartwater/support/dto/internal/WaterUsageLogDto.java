package com.codecrew.smartwater.support.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaterUsageLogDto {
    private Long id;
    private Long meterId;
    private String meterNumber;
    private LocalDate readingDate;
    private BigDecimal currentReading;
    private BigDecimal consumption;
    private Boolean isSimulated;
}