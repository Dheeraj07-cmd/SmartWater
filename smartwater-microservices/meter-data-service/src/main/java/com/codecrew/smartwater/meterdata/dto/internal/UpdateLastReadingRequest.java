package com.codecrew.smartwater.meterdata.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLastReadingRequest {
    private BigDecimal lastReadingValue;
    private LocalDate lastReadingDate;
}