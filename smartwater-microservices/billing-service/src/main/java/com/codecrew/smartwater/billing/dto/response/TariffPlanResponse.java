package com.codecrew.smartwater.billing.dto.response;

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
public class TariffPlanResponse {
    private Long id;
    private Long apartmentId;
    private String planName;
    private BigDecimal baseRatePerKl;
    private BigDecimal tier1ThresholdKl;
    private BigDecimal tier2RatePerKl;
    private BigDecimal tier2ThresholdKl;
    private BigDecimal tier3RatePerKl;
    private LocalDate effectiveFrom;
    private Boolean isActive;
}