package com.codecrew.smartwater.billing.dto.response;

import com.codecrew.smartwater.common.enums.CycleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCycleResponse {
    private Long id;
    private Long apartmentId;
    private String cycleName;
    private LocalDate startDate;
    private LocalDate endDate;
    private CycleStatus status;
}