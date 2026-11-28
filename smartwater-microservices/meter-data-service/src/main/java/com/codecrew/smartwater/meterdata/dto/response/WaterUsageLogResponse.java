package com.codecrew.smartwater.meterdata.dto.response;

import com.codecrew.smartwater.common.enums.ReadingSource;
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
public class WaterUsageLogResponse {
    private Long id;
    private Long meterId;
    private String meterNumber;
    private LocalDate readingDate;
    private BigDecimal currentReading;
    private BigDecimal consumption;
    private ReadingSource readingSource;
    private Boolean isSimulated;
}