package com.codecrew.smartwater.infrastructure.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TariffSimulationResponse {
    private String referencePeriod;
    private BigDecimal totalConsumptionKl;
    private BigDecimal currentProjectedRevenue;
    private BigDecimal simulatedProjectedRevenue;
    private BigDecimal revenueDifference;
    private BigDecimal percentageChange;
}