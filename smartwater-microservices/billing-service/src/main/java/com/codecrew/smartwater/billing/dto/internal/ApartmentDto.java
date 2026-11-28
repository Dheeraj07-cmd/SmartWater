package com.codecrew.smartwater.billing.dto.internal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApartmentDto {
    private Long id;
    private String name;
    private String address;
    private Integer totalFlats;
    private BigDecimal commonAreaSqFt;
}