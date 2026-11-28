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
public class HouseholdResponse {
    private Long id;
    private String flatNumber;
    private Integer floor;
    private BigDecimal areaSqFt;
    private Integer occupantsCount;
    private Long apartmentId;
    private Long residentId;
    private String residentName;
    private Long meterId;
    private String meterNumber;
}