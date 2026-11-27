package com.codecrew.smartwater.user.dto.response;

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
    private String apartmentName;
    private String flatNumber;
    private BigDecimal areaSqFt;
    private Long meterId;
    private String meterNumber;
    private String meterStatus;
}