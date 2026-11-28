package com.codecrew.smartwater.billing.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class TariffPlanRequest {
    @NotNull(message = "Apartment ID is required")
    private Long apartmentId;
    @NotBlank(message = "Plan name is required")
    private String planName;
    @NotNull(message = "Base rate per kL is required")
    private BigDecimal baseRatePerKl;
    @NotNull(message = "Tier 1 threshold is required")
    private BigDecimal tier1ThresholdKl;
    @NotNull(message = "Tier 2 rate per kL is required")
    private BigDecimal tier2RatePerKl;
    private BigDecimal tier2ThresholdKl;
    private BigDecimal tier3RatePerKl;
    @NotNull(message = "Effective date is required")
    private LocalDate effectiveFrom;
}