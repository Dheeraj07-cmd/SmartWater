package com.codecrew.smartwater.infrastructure.dto.response;

import com.codecrew.smartwater.common.enums.MeterStatus;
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
public class WaterMeterResponse {
    private Long id;
    private String meterNumber;
    private LocalDate installationDate;
    private MeterStatus status;
    private Boolean isVirtual;
    private BigDecimal lastReadingValue;
    private LocalDate lastReadingDate;
    private Long householdId;
    private Long apartmentId;
    private String flatNumber;
}