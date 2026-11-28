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
public class HouseholdSummaryDto {
    private Long householdId;
    private Long apartmentId;
    private String apartmentName;
    private Long residentId;
    private String flatNumber;
    private BigDecimal areaSqFt;
    private Integer occupantsCount;
    private Long meterId;
    private String meterNumber;
    private String meterStatus;
}